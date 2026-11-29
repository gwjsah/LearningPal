package com.learningpal.service;

import com.learningpal.dto.CreateInstitutionRequest;
import com.learningpal.dto.InstitutionDetailDto;
import com.learningpal.dto.InstitutionSummaryDto;
import com.learningpal.dto.MessageResponse;
import com.learningpal.dto.UserDto;
import com.learningpal.entity.Institution;
import com.learningpal.entity.InstitutionStatus;
import com.learningpal.entity.Role;
import com.learningpal.entity.User;
import com.learningpal.entity.UserStatus;
import com.learningpal.exception.BadRequestException;
import com.learningpal.exception.ConflictException;
import com.learningpal.exception.DuplicateEmailException;
import com.learningpal.exception.ResourceNotFoundException;
import com.learningpal.repository.ClassEntityRepository;
import com.learningpal.repository.InstitutionRepository;
import com.learningpal.repository.UserRepository;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Service managing platform super-administrator capabilities:
 * creating educational institutions and provisioning their initial administrative users.
 */
@Service
public class SuperAdminService {

    private static final Pattern PASSWORD_PATTERN = Pattern.compile("^(?=.*[A-Za-z])(?=.*\\d).{8,72}$");

    private final InstitutionRepository institutionRepository;
    private final UserRepository userRepository;
    private final ClassEntityRepository classEntityRepository;
    private final PasswordEncoder passwordEncoder;

    public SuperAdminService(
            InstitutionRepository institutionRepository,
            UserRepository userRepository,
            ClassEntityRepository classEntityRepository,
            PasswordEncoder passwordEncoder) {
        this.institutionRepository = institutionRepository;
        this.userRepository = userRepository;
        this.classEntityRepository = classEntityRepository;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * Provisions a new institution and its primary administrator account atomically in one transaction.
     */
    @Transactional
    public InstitutionDetailDto createInstitution(CreateInstitutionRequest request) {
        if (!PASSWORD_PATTERN.matcher(request.adminPassword()).matches()) {
            throw new BadRequestException("Admin password must be at least 8 characters and include at least one letter and one number");
        }

        String trimmedName = request.name() != null ? request.name().trim() : "";
        if (trimmedName.isEmpty() || trimmedName.length() > 150 || trimmedName.chars().anyMatch(Character::isISOControl)) {
            throw new BadRequestException("Institution name must be 1 to 150 non-control characters");
        }
        String trimmedAdminName = request.adminFullName() != null ? request.adminFullName().trim() : "";
        if (trimmedAdminName.isEmpty() || trimmedAdminName.length() > 120 || trimmedAdminName.chars().anyMatch(Character::isISOControl)) {
            throw new BadRequestException("Admin full name must be 1 to 120 non-control characters");
        }

        String code = request.code();
        if (code == null || code.isBlank()) {
            // Generate readable unique code
            code = "INST-" + UUID.randomUUID().toString().replace("-", "").substring(0, 6).toUpperCase(Locale.ROOT);
            while (institutionRepository.existsByCode(code)) {
                code = "INST-" + UUID.randomUUID().toString().replace("-", "").substring(0, 6).toUpperCase(Locale.ROOT);
            }
        } else {
            code = code.trim().toUpperCase(Locale.ROOT);
            if (code.length() > 64) {
                throw new BadRequestException("Institution code must be 64 characters or fewer");
            }
            if (institutionRepository.existsByCode(code)) {
                throw new ConflictException("Institution code already exists: " + code);
            }
        }

        String normalizedEmail = request.adminEmail().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new DuplicateEmailException("An account with this email already exists: " + normalizedEmail);
        }

        Institution institution = new Institution(trimmedName, code, InstitutionStatus.ACTIVE);
        Institution savedInstitution = institutionRepository.save(institution);

        User admin = new User(
                trimmedAdminName,
                normalizedEmail,
                passwordEncoder.encode(request.adminPassword()),
                Role.ADMIN,
                UserStatus.ACTIVE,
                savedInstitution
        );
        User savedAdmin = userRepository.save(admin);

        return InstitutionDetailDto.fromEntity(savedInstitution, UserDto.fromEntity(savedAdmin));
    }

    /**
     * Lists all platform institutions along with their registered user and class counts.
     */
    @Transactional(readOnly = true)
    public List<InstitutionSummaryDto> getInstitutions() {
        return institutionRepository.findAll().stream().map(inst -> {
            long userCount = userRepository.countByInstitution(inst);
            long classCount = classEntityRepository.countByInstitution(inst);
            return InstitutionSummaryDto.fromEntity(inst, userCount, classCount);
        }).toList();
    }

    /**
     * Lists platform users with optional filtering by role, institution, status, and name/email search.
     */
    @Transactional(readOnly = true)
    public List<UserDto> getUsers(Role role, Long institutionId, UserStatus status, String search) {
        String normalizedSearch = search == null ? null : search.trim().toLowerCase(Locale.ROOT);
        boolean hasSearch = normalizedSearch != null && !normalizedSearch.isEmpty();

        return userRepository.findAll(Sort.by(Sort.Direction.DESC, "createdAt")).stream()
                .filter(u -> role == null || u.getRole() == role)
                .filter(u -> institutionId == null || (u.getInstitution() != null && institutionId.equals(u.getInstitution().getId())))
                .filter(u -> status == null || u.getStatus() == status)
                .filter(u -> !hasSearch
                        || (u.getFullName() != null && u.getFullName().toLowerCase(Locale.ROOT).contains(normalizedSearch))
                        || (u.getEmail() != null && u.getEmail().toLowerCase(Locale.ROOT).contains(normalizedSearch)))
                .map(UserDto::fromEntity)
                .toList();
    }

    /**
     * Deactivates a user account across any institution (refuses to deactivate SUPER_ADMIN).
     */
    @Transactional
    public MessageResponse deactivateUser(Long targetUserId) {
        User target = userRepository.findById(targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + targetUserId));
        if (target.getRole() == Role.SUPER_ADMIN) {
            throw new BadRequestException("Cannot deactivate a platform super administrator");
        }
        if (target.getStatus() != UserStatus.ACTIVE) {
            throw new BadRequestException("Only active users can be deactivated");
        }
        target.setStatus(UserStatus.DEACTIVATED);
        userRepository.save(target);
        return new MessageResponse("User " + target.getFullName() + " deactivated successfully");
    }

    /**
     * Reactivates a deactivated user account across any institution (refuses PENDING, REJECTED, or SUPER_ADMIN).
     */
    @Transactional
    public MessageResponse reactivateUser(Long targetUserId) {
        User target = userRepository.findById(targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + targetUserId));
        if (target.getRole() == Role.SUPER_ADMIN) {
            throw new BadRequestException("Cannot modify a platform super administrator");
        }
        if (target.getStatus() != UserStatus.DEACTIVATED) {
            throw new BadRequestException("Only deactivated users can be reactivated");
        }
        target.setStatus(UserStatus.ACTIVE);
        userRepository.save(target);
        return new MessageResponse("User " + target.getFullName() + " reactivated successfully");
    }
}

