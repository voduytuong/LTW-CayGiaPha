package com.giapha.modules.community.service;

import com.giapha.common.audit.AuditAction;
import com.giapha.common.audit.AuditLogger;
import com.giapha.common.exception.ApiException;
import com.giapha.common.exception.ErrorCode;
import com.giapha.common.security.AuthenticatedUser;
import com.giapha.common.security.CurrentUser;
import com.giapha.common.security.PermissionGuard;
import com.giapha.modules.auth.api.ConfigQuery;
import com.giapha.modules.auth.api.MembershipQuery;
import com.giapha.modules.auth.api.MembershipView;
import com.giapha.modules.community.api.MediaCommand;
import com.giapha.modules.community.api.MediaQuery;
import com.giapha.modules.community.dto.MediaResponse;
import com.giapha.modules.community.entity.Media;
import com.giapha.modules.community.repository.MediaRepository;
import com.giapha.modules.community.service.FileTypeDetector.DetectedFileType;
import com.giapha.modules.genealogy.api.FamilyQuery;
import java.io.IOException;
import java.io.InputStream;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * Tải lên và đọc tệp đính kèm dùng chung có kiểm tra định dạng thật, dung lượng và quyền dòng họ (NFR-20).
 * Module khác chỉ gọi qua {@link MediaQuery} và {@link MediaCommand}.
 */
@Service
public class MediaService implements MediaQuery, MediaCommand {

    private static final long BYTES_PER_MB = 1024L * 1024L;
    private static final long MAX_PDF_BYTES = 10L * BYTES_PER_MB;
    private static final Set<String> ALLOWED_PURPOSES = Set.of("POST", "EVENT", "AVATAR", "HERITAGE");

    private final MediaRepository mediaRepository;
    private final MediaStorage mediaStorage;
    private final FileTypeDetector fileTypeDetector;
    private final ConfigQuery configQuery;
    private final MembershipQuery memberships;
    private final PermissionGuard guard;
    private final FamilyQuery families;
    private final AuditLogger auditLogger;

    public MediaService(MediaRepository mediaRepository, MediaStorage mediaStorage,
                        FileTypeDetector fileTypeDetector, ConfigQuery configQuery,
                        MembershipQuery memberships, PermissionGuard guard,
                        FamilyQuery families, AuditLogger auditLogger) {
        this.mediaRepository = mediaRepository;
        this.mediaStorage = mediaStorage;
        this.fileTypeDetector = fileTypeDetector;
        this.configQuery = configQuery;
        this.memberships = memberships;
        this.guard = guard;
        this.families = families;
        this.auditLogger = auditLogger;
    }

    /**
     * Tải lên ảnh (tối đa theo upload.max_image_mb) hoặc PDF (tối đa 10 MB) và lưu tên UUID.
     *
     * @param requestedFamilyId chỉ dùng cho Quản trị viên, vì họ không thuộc dòng họ nào (SRS-07)
     */
    @Transactional
    public MediaResponse upload(MultipartFile file, String purpose, UUID requestedFamilyId) {
        UUID familyId = resolveFamilyId(requestedFamilyId);
        guard.requireMember(familyId);

        String normalizedPurpose = normalizePurpose(purpose);
        if (file == null || file.isEmpty() || file.getSize() <= 0) {
            throw ApiException.invalidField("file", "Vui lòng chọn tệp cần tải lên");
        }

        DetectedFileType detected = detectRealType(file);
        checkDeclaredMime(detected, file.getContentType());
        checkFormatAndSize(detected, normalizedPurpose, file.getSize());

        String ownerType = normalizedPurpose != null
                ? normalizedPurpose
                : (detected.pdf() ? "HERITAGE" : "POST");
        String safeOriginalName = fileTypeDetector.sanitizeOriginalName(
                file.getOriginalFilename(), detected.extension());

        // Mở lại luồng mới từ MultipartFile vì detect đã đọc mất 16 byte đầu.
        String storageKey = storeContent(file, detected.extension());
        try {
            Media saved = mediaRepository.saveAndFlush(new Media(
                    familyId, ownerType, storageKey, safeOriginalName, detected.mimeType(), file.getSize()));
            auditLogger.log(AuditAction.MEDIA_UPLOADED, "MEDIA", saved.getId(), familyId, null);
            return MediaResponse.from(saved);
        } catch (RuntimeException ex) {
            mediaStorage.deleteQuietly(storageKey);
            throw ex;
        }
    }

    /** Đọc nội dung nhị phân của tệp sau khi kiểm quyền theo family_id đã lưu (SRS-06). */
    @Transactional(readOnly = true)
    public MediaContent download(UUID mediaId) {
        Media media = findActive(mediaId);
        guard.requireMember(media.getFamilyId());
        Resource resource = mediaStorage.loadAsResource(media.getStorageKey());
        return new MediaContent(resource, media.getMimeType(), media.getOriginalName(), media.getFileSize());
    }

    @Override
    @Transactional(readOnly = true)
    public MediaView getMedia(UUID mediaId) {
        return toView(findActive(mediaId));
    }

    @Override
    @Transactional(readOnly = true)
    public MediaView requireInFamily(UUID mediaId, UUID familyId) {
        Media media = findActive(mediaId);
        if (!media.getFamilyId().equals(familyId)) {
            throw new ApiException(ErrorCode.PERM_001);
        }
        return toView(media);
    }

    @Override
    @Transactional(readOnly = true)
    public List<MediaView> findByOwner(UUID familyId, String ownerType, UUID ownerId) {
        return mediaRepository
                .findByFamilyIdAndOwnerTypeAndOwnerIdAndDeletedAtIsNullOrderByCreatedAtAsc(
                        familyId, ownerType, ownerId)
                .stream()
                .map(MediaService::toView)
                .toList();
    }

    @Override
    @Transactional
    public void attachToOwner(UUID familyId, String ownerType, UUID ownerId, Collection<UUID> mediaIds) {
        if (mediaIds == null || mediaIds.isEmpty()) {
            return;
        }
        String normalizedOwnerType = normalizePurpose(ownerType);
        if (normalizedOwnerType == null) {
            throw ApiException.invalidField("ownerType", "Mục đích tệp không hợp lệ");
        }
        Set<UUID> uniqueIds = new LinkedHashSet<>();
        for (UUID id : mediaIds) {
            if (id != null) {
                uniqueIds.add(id);
            }
        }
        if (uniqueIds.isEmpty()) {
            return;
        }

        AuthenticatedUser caller = CurrentUser.find().orElse(null);
        Map<UUID, Media> found = new HashMap<>();
        for (Media media : mediaRepository.findActiveForUpdate(uniqueIds)) {
            found.put(media.getId(), media);
        }
        for (UUID id : uniqueIds) {
            Media media = found.get(id);
            if (media == null) {
                throw new ApiException(ErrorCode.NOT_FOUND_001);
            }
            if (!familyId.equals(media.getFamilyId())) {
                throw new ApiException(ErrorCode.PERM_001);
            }
            if (caller != null && !caller.isSystemAdmin()
                    && media.getOwnerId() == null
                    && media.getCreatedBy() != null
                    && !caller.userId().equals(media.getCreatedBy())) {
                throw new ApiException(ErrorCode.PERM_001);
            }
            if (!normalizedOwnerType.equals(media.getOwnerType())) {
                throw ApiException.invalidField("mediaIds", "Tệp không đúng mục đích sử dụng");
            }
            if (media.getOwnerId() != null && !media.getOwnerId().equals(ownerId)) {
                throw ApiException.invalidField("mediaIds", "Tệp đã được gắn cho nội dung khác");
            }
            media.attachTo(normalizedOwnerType, ownerId);
        }
        mediaRepository.saveAllAndFlush(found.values());
    }

    @Override
    @Transactional
    public void deleteByOwner(UUID familyId, String ownerType, UUID ownerId) {
        List<Media> attached = mediaRepository
                .findByFamilyIdAndOwnerTypeAndOwnerIdAndDeletedAtIsNullOrderByCreatedAtAsc(
                        familyId, ownerType, ownerId);
        if (attached.isEmpty()) {
            return;
        }
        for (Media media : attached) {
            media.softDelete();
        }
        mediaRepository.saveAllAndFlush(attached);
    }

    @Override
    @Transactional
    public int cleanupOrphaned(Instant createdBefore) {
        List<Media> orphans = mediaRepository
                .findByOwnerIdIsNullAndDeletedAtIsNullAndCreatedAtBefore(createdBefore);
        if (orphans.isEmpty()) {
            return 0;
        }
        for (Media media : orphans) {
            media.softDelete();
        }
        mediaRepository.saveAllAndFlush(orphans);
        for (Media media : orphans) {
            mediaStorage.deleteQuietly(media.getStorageKey());
        }
        return orphans.size();
    }

    public record MediaContent(Resource resource, String mimeType, String originalName, long fileSize) {
    }

    /** Thành viên luôn tải vào dòng họ của mình, không theo mã do trình duyệt gửi lên (SRS 5.5). */
    private UUID resolveFamilyId(UUID requestedFamilyId) {
        AuthenticatedUser user = CurrentUser.require();
        if (user.isSystemAdmin()) {
            if (requestedFamilyId == null) {
                throw ApiException.invalidField("familyId", "Quản trị viên cần chọn dòng họ");
            }
            return families.getFamily(requestedFamilyId).id();
        }
        MembershipView membership = memberships.getMembership(user.userId());
        if (membership == null) {
            throw new ApiException(ErrorCode.PERM_002);
        }
        return membership.familyId();
    }

    private static String normalizePurpose(String purpose) {
        if (purpose == null || purpose.isBlank()) {
            return null;
        }
        String normalized = purpose.trim().toUpperCase(Locale.ROOT);
        if (!ALLOWED_PURPOSES.contains(normalized)) {
            throw ApiException.invalidField("purpose", "Mục đích tệp không hợp lệ");
        }
        return normalized;
    }

    private DetectedFileType detectRealType(MultipartFile file) {
        try (InputStream detectStream = file.getInputStream()) {
            return fileTypeDetector.detect(detectStream)
                    .orElseThrow(() -> new ApiException(ErrorCode.FILE_002));
        } catch (IOException ex) {
            throw new ApiException(ErrorCode.SERVER_001);
        }
    }

    private void checkDeclaredMime(DetectedFileType detected, String declaredMime) {
        if (declaredMime == null || declaredMime.isBlank()) {
            return;
        }
        String baseMime = declaredMime.split(";")[0].trim().toLowerCase(Locale.ROOT);
        if ("application/octet-stream".equals(baseMime)) {
            return;
        }
        if (!fileTypeDetector.matchesDeclaredMime(detected, declaredMime)) {
            throw new ApiException(ErrorCode.FILE_002);
        }
    }

    private void checkFormatAndSize(DetectedFileType detected, String purpose, long fileSize) {
        if (detected.image()) {
            Set<String> allowedExtensions = parseAllowedImageExtensions(
                    configQuery.getString("upload.allowed_image_types"));
            if (!allowedExtensions.contains(detected.extension())) {
                throw new ApiException(ErrorCode.FILE_002);
            }
            long maxImageBytes = (long) configQuery.getInt("upload.max_image_mb") * BYTES_PER_MB;
            if (fileSize > maxImageBytes) {
                throw new ApiException(ErrorCode.FILE_001);
            }
            return;
        }

        // PDF chỉ chấp nhận cho tài liệu di sản (hoặc khi chưa truyền purpose) với trần 10 MB.
        boolean allowPdf = purpose == null || "HERITAGE".equals(purpose);
        if (!fileTypeDetector.isAllowedForPurpose(detected, allowPdf)) {
            throw new ApiException(ErrorCode.FILE_002);
        }
        if (fileSize > MAX_PDF_BYTES) {
            throw new ApiException(ErrorCode.FILE_001);
        }
    }

    private String storeContent(MultipartFile file, String extension) {
        try (InputStream contentStream = file.getInputStream()) {
            return mediaStorage.store(contentStream, extension);
        } catch (IOException ex) {
            throw new ApiException(ErrorCode.SERVER_001);
        }
    }

    private Media findActive(UUID mediaId) {
        return mediaRepository.findByIdAndDeletedAtIsNull(mediaId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND_001));
    }

    private static Set<String> parseAllowedImageExtensions(String raw) {
        if (raw == null || raw.isBlank()) {
            return Set.of();
        }
        Set<String> result = new LinkedHashSet<>();
        for (String part : raw.split(",")) {
            String ext = part.trim().toLowerCase(Locale.ROOT);
            if ("jpeg".equals(ext)) {
                ext = "jpg";
            }
            if (!ext.isEmpty()) {
                result.add(ext);
            }
        }
        return result;
    }

    private static MediaView toView(Media media) {
        return new MediaView(
                media.getId(),
                media.getFamilyId(),
                media.getOwnerType(),
                media.getOwnerId(),
                media.contentUrl(),
                media.getMimeType(),
                media.getOriginalName(),
                media.getFileSize(),
                media.getCreatedAt());
    }
}
