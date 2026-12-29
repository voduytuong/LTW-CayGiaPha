package com.giapha.modules.community.entity;

import com.giapha.common.audit.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.UUID;

/** Tệp đính kèm dùng chung cho bài đăng, ảnh đại diện, sự kiện và di sản (NFR-20). */
@Entity
@Table(name = "media")
public class Media extends BaseEntity {

    @Column(name = "family_id", nullable = false, updatable = false)
    private UUID familyId;

    @Column(name = "owner_type", nullable = false, length = 30)
    private String ownerType;

    @Column(name = "owner_id")
    private UUID ownerId;

    @Column(name = "storage_key", nullable = false, updatable = false, length = 255)
    private String storageKey;

    @Column(name = "original_name", length = 255)
    private String originalName;

    @Column(name = "mime_type", nullable = false, updatable = false, length = 100)
    private String mimeType;

    @Column(name = "file_size", nullable = false, updatable = false)
    private long fileSize;

    protected Media() {
    }

    public Media(UUID familyId, String ownerType, String storageKey, String originalName,
                 String mimeType, long fileSize) {
        this.familyId = familyId;
        this.ownerType = ownerType;
        this.storageKey = storageKey;
        this.originalName = originalName;
        this.mimeType = mimeType;
        this.fileSize = fileSize;
    }

    /** Gắn tệp đã tải lên vào đối tượng sở hữu (bài đăng, sự kiện, hồ sơ, di sản). */
    public void attachTo(String ownerType, UUID ownerId) {
        this.ownerType = ownerType;
        this.ownerId = ownerId;
    }

    /** Đường dẫn API đọc tệp có kiểm quyền; không lộ đường dẫn vật lý trên ổ đĩa. */
    public String contentUrl() {
        return "/api/v1/media/" + id + "/content";
    }

    public UUID getFamilyId() {
        return familyId;
    }

    public String getOwnerType() {
        return ownerType;
    }

    public UUID getOwnerId() {
        return ownerId;
    }

    public String getStorageKey() {
        return storageKey;
    }

    public String getOriginalName() {
        return originalName;
    }

    public String getMimeType() {
        return mimeType;
    }

    public long getFileSize() {
        return fileSize;
    }
}
