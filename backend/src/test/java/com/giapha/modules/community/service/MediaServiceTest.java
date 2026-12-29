package com.giapha.modules.community.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.giapha.common.audit.AuditAction;
import com.giapha.common.audit.AuditLogger;
import com.giapha.common.exception.ApiException;
import com.giapha.common.exception.ErrorCode;
import com.giapha.common.security.AuthenticatedUser;
import com.giapha.common.security.PermissionGuard;
import com.giapha.modules.auth.api.ConfigQuery;
import com.giapha.modules.auth.api.MembershipQuery;
import com.giapha.modules.auth.api.MembershipView;
import com.giapha.modules.community.dto.MediaResponse;
import com.giapha.modules.community.entity.Media;
import com.giapha.modules.community.repository.MediaRepository;
import com.giapha.modules.community.service.MediaService.MediaContent;
import com.giapha.modules.genealogy.api.FamilyQuery;
import com.giapha.modules.genealogy.api.FamilyQuery.FamilyView;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

/** Kiểm thử tải tệp, giới hạn dung lượng, tên UUID và kiểm quyền MediaService (NFR-20). */
class MediaServiceTest {

    private static final int BYTES_PER_MB = 1024 * 1024;

    @TempDir
    Path tempDir;

    private final MediaRepository mediaRepository = mock(MediaRepository.class);
    private final ConfigQuery configQuery = mock(ConfigQuery.class);
    private final MembershipQuery memberships = mock(MembershipQuery.class);
    private final PermissionGuard guard = mock(PermissionGuard.class);
    private final FamilyQuery families = mock(FamilyQuery.class);
    private final AuditLogger auditLogger = mock(AuditLogger.class);
    private final FileTypeDetector detector = new FileTypeDetector();

    private MediaStorage mediaStorage;
    private MediaService mediaService;

    private final UUID userId = UUID.randomUUID();
    private final UUID familyId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        mediaStorage = new MediaStorage(tempDir);
        mediaService = new MediaService(mediaRepository, mediaStorage, detector, configQuery, memberships, guard,
                families, auditLogger);

        AuthenticatedUser caller = new AuthenticatedUser(userId, UUID.randomUUID(), Set.of("MEMBER"));
        SecurityContextHolder.getContext()
                .setAuthentication(new UsernamePasswordAuthenticationToken(caller, null, List.of()));
        when(memberships.getMembership(userId)).thenReturn(new MembershipView(familyId, null, "MEMBER"));
        when(configQuery.getInt("upload.max_image_mb")).thenReturn(5);
        when(configQuery.getString("upload.allowed_image_types")).thenReturn("jpg,png,webp");
        when(mediaRepository.saveAndFlush(any(Media.class))).thenAnswer(invocation -> {
            Media entity = invocation.getArgument(0);
            ReflectionTestUtils.setField(entity, "id", UUID.randomUUID());
            ReflectionTestUtils.setField(entity, "createdAt", Instant.parse("2026-12-29T10:00:00Z"));
            return entity;
        });
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void upload_validJpeg_savesWithUuidAndPreservesAllBytes() throws IOException {
        byte[] content = validJpeg(4096);
        MockMultipartFile file = new MockMultipartFile(
                "file", "25.12.2026 họp họ.jpg", "image/jpeg", content);

        MediaResponse response = mediaService.upload(file, "POST", null);

        assertThat(response.id()).isNotNull();
        assertThat(response.url()).isEqualTo("/api/v1/media/" + response.id() + "/content");
        assertThat(response.mimeType()).isEqualTo("image/jpeg");
        assertThat(response.originalName()).isEqualTo("25.12.2026 họp họ.jpg");
        assertThat(response.fileSize()).isEqualTo(content.length);

        ArgumentCaptor<Media> captor = ArgumentCaptor.forClass(Media.class);
        verify(mediaRepository).saveAndFlush(captor.capture());
        String storageKey = captor.getValue().getStorageKey();
        assertThat(storageKey).matches("[0-9a-f-]{36}\\.jpg");
        assertThat(response.url()).doesNotContain(storageKey);

        // Kiểm tra mở lại luồng thành công: tệp lưu xuống giữ nguyên cả 16 byte đầu.
        Path storedFile = tempDir.resolve(storageKey);
        assertThat(Files.readAllBytes(storedFile)).isEqualTo(content);
    }

    @Test
    void upload_exeRenamedToJpg_throwsFile002AndWritesNothing() throws IOException {
        byte[] exeBytes = new byte[]{0x4D, 0x5A, (byte) 0x90, 0x00, 0x03, 0x00, 0x00, 0x00};
        MockMultipartFile fakeJpg = new MockMultipartFile("file", "photo.jpg", "image/jpeg", exeBytes);

        assertThatThrownBy(() -> mediaService.upload(fakeJpg, "POST", null))
                .isInstanceOfSatisfying(ApiException.class,
                        ex -> assertThat(ex.getCode()).isEqualTo(ErrorCode.FILE_002));
        assertNoFilesStored();
    }

    @Test
    void upload_imageOverConfigLimit_throwsFile001AndWritesNothing() throws IOException {
        byte[] oversizedJpeg = validJpeg(5 * BYTES_PER_MB + 1);
        MockMultipartFile file = new MockMultipartFile("file", "big.jpg", "image/jpeg", oversizedJpeg);

        assertThatThrownBy(() -> mediaService.upload(file, "POST", null))
                .isInstanceOfSatisfying(ApiException.class,
                        ex -> assertThat(ex.getCode()).isEqualTo(ErrorCode.FILE_001));
        assertNoFilesStored();
    }

    @Test
    void upload_imageTypeDisabledInConfig_throwsFile002() throws IOException {
        when(configQuery.getString("upload.allowed_image_types")).thenReturn("png,webp");
        MockMultipartFile file = new MockMultipartFile("file", "a.jpg", "image/jpeg", validJpeg(256));

        assertThatThrownBy(() -> mediaService.upload(file, "POST", null))
                .isInstanceOfSatisfying(ApiException.class,
                        ex -> assertThat(ex.getCode()).isEqualTo(ErrorCode.FILE_002));
        assertNoFilesStored();
    }

    @Test
    void upload_validPdfUpTo10MbForHeritage_succeeds() throws IOException {
        byte[] pdfBytes = validPdf(6 * BYTES_PER_MB);
        MockMultipartFile file = new MockMultipartFile(
                "file", "gia-pha-1990.pdf", "application/pdf", pdfBytes);

        MediaResponse response = mediaService.upload(file, "HERITAGE", null);

        assertThat(response.mimeType()).isEqualTo("application/pdf");
        assertThat(response.fileSize()).isEqualTo(pdfBytes.length);
    }

    @Test
    void upload_pdfOver10Mb_throwsFile001AndWritesNothing() throws IOException {
        byte[] hugePdf = validPdf(10 * BYTES_PER_MB + 1);
        MockMultipartFile file = new MockMultipartFile(
                "file", "tailieu.pdf", "application/pdf", hugePdf);

        assertThatThrownBy(() -> mediaService.upload(file, "HERITAGE", null))
                .isInstanceOfSatisfying(ApiException.class,
                        ex -> assertThat(ex.getCode()).isEqualTo(ErrorCode.FILE_001));
        assertNoFilesStored();
    }

    @Test
    void upload_pdfForPostPurpose_throwsFile002() throws IOException {
        MockMultipartFile file = new MockMultipartFile(
                "file", "tailieu.pdf", "application/pdf", validPdf(1024));

        assertThatThrownBy(() -> mediaService.upload(file, "POST", null))
                .isInstanceOfSatisfying(ApiException.class,
                        ex -> assertThat(ex.getCode()).isEqualTo(ErrorCode.FILE_002));
        assertNoFilesStored();
    }

    @Test
    void upload_withoutApprovedFamily_throwsPerm002() {
        when(memberships.getMembership(userId)).thenReturn(null);
        MockMultipartFile file = new MockMultipartFile("file", "a.jpg", "image/jpeg", validJpeg(128));

        assertThatThrownBy(() -> mediaService.upload(file, "POST", null))
                .isInstanceOfSatisfying(ApiException.class,
                        ex -> assertThat(ex.getCode()).isEqualTo(ErrorCode.PERM_002));
    }

    @Test
    void upload_isAudited() {
        MockMultipartFile file = new MockMultipartFile("file", "a.jpg", "image/jpeg", validJpeg(128));

        MediaResponse response = mediaService.upload(file, "POST", null);

        verify(auditLogger).log(AuditAction.MEDIA_UPLOADED, "MEDIA", response.id(), familyId, null);
    }

    @Test
    void upload_auditFails_removesStoredFile() throws IOException {
        doThrow(new IllegalStateException("không ghi được nhật ký"))
                .when(auditLogger).log(any(), any(), any(), any(), any());
        MockMultipartFile file = new MockMultipartFile("file", "a.jpg", "image/jpeg", validJpeg(128));

        assertThatThrownBy(() -> mediaService.upload(file, "POST", null)).isInstanceOf(IllegalStateException.class);
        assertNoFilesStored();
    }

    @Test
    void upload_bySystemAdmin_requiresExistingFamily() {
        loginAsSystemAdmin();
        MockMultipartFile file = new MockMultipartFile("file", "a.jpg", "image/jpeg", validJpeg(128));

        assertThatThrownBy(() -> mediaService.upload(file, "POST", null))
                .isInstanceOfSatisfying(ApiException.class, ex -> {
                    assertThat(ex.getCode()).isEqualTo(ErrorCode.VALID_001);
                    assertThat(ex.getDetails()).containsKey("familyId");
                });

        when(families.getFamily(familyId)).thenReturn(new FamilyView(familyId, "Họ Nguyễn", null));
        mediaService.upload(file, "POST", familyId);

        ArgumentCaptor<Media> captor = ArgumentCaptor.forClass(Media.class);
        verify(mediaRepository).saveAndFlush(captor.capture());
        assertThat(captor.getValue().getFamilyId()).isEqualTo(familyId);
    }

    @Test
    void upload_byMember_ignoresRequestedFamily() {
        MockMultipartFile file = new MockMultipartFile("file", "a.jpg", "image/jpeg", validJpeg(128));

        mediaService.upload(file, "POST", UUID.randomUUID());

        ArgumentCaptor<Media> captor = ArgumentCaptor.forClass(Media.class);
        verify(mediaRepository).saveAndFlush(captor.capture());
        assertThat(captor.getValue().getFamilyId()).isEqualTo(familyId);
    }

    @Test
    void download_otherFamily_throwsPerm001() throws IOException {
        UUID otherFamilyId = UUID.randomUUID();
        UUID mediaId = UUID.randomUUID();
        String key = mediaStorage.store(new ByteArrayInputStream(validJpeg(64)), "jpg");
        Media media = new Media(otherFamilyId, "POST", key, "anh.jpg", "image/jpeg", 64);
        ReflectionTestUtils.setField(media, "id", mediaId);

        when(mediaRepository.findByIdAndDeletedAtIsNull(mediaId)).thenReturn(Optional.of(media));
        doThrow(new ApiException(ErrorCode.PERM_001)).when(guard).requireMember(otherFamilyId);

        assertThatThrownBy(() -> mediaService.download(mediaId))
                .isInstanceOfSatisfying(ApiException.class,
                        ex -> assertThat(ex.getCode()).isEqualTo(ErrorCode.PERM_001));
    }

    @Test
    void download_sameFamily_returnsStoredResource() throws IOException {
        byte[] content = validJpeg(256);
        UUID mediaId = UUID.randomUUID();
        String key = mediaStorage.store(new ByteArrayInputStream(content), "jpg");
        Media media = new Media(familyId, "POST", key, "hop-ho.jpg", "image/jpeg", content.length);
        ReflectionTestUtils.setField(media, "id", mediaId);
        when(mediaRepository.findByIdAndDeletedAtIsNull(mediaId)).thenReturn(Optional.of(media));

        MediaContent downloaded = mediaService.download(mediaId);

        assertThat(downloaded.mimeType()).isEqualTo("image/jpeg");
        assertThat(downloaded.originalName()).isEqualTo("hop-ho.jpg");
        assertThat(downloaded.resource().getContentAsByteArray()).isEqualTo(content);
        verify(guard).requireMember(familyId);
    }

    @Test
    void storage_rejectsPathTraversalKey() {
        assertThatThrownBy(() -> mediaStorage.loadAsResource("../secret.txt"))
                .isInstanceOfSatisfying(ApiException.class,
                        ex -> assertThat(ex.getCode()).isEqualTo(ErrorCode.NOT_FOUND_001));
    }

    private void loginAsSystemAdmin() {
        UUID adminId = UUID.randomUUID();
        AuthenticatedUser admin = new AuthenticatedUser(adminId, UUID.randomUUID(), Set.of("MEMBER", "SYSTEM_ADMIN"));
        SecurityContextHolder.getContext()
                .setAuthentication(new UsernamePasswordAuthenticationToken(admin, null, List.of()));
    }

    private void assertNoFilesStored() throws IOException {
        try (var stream = Files.list(tempDir)) {
            assertThat(stream.count()).isZero();
        }
    }

    private static byte[] validJpeg(int size) {
        byte[] bytes = new byte[size];
        bytes[0] = (byte) 0xFF;
        bytes[1] = (byte) 0xD8;
        bytes[2] = (byte) 0xFF;
        bytes[3] = (byte) 0xE0;
        for (int i = 4; i < size; i++) {
            bytes[i] = (byte) (i % 127);
        }
        return bytes;
    }

    private static byte[] validPdf(int size) {
        byte[] bytes = new byte[size];
        byte[] header = "%PDF-1.7\n".getBytes(StandardCharsets.US_ASCII);
        System.arraycopy(header, 0, bytes, 0, header.length);
        return bytes;
    }
}
