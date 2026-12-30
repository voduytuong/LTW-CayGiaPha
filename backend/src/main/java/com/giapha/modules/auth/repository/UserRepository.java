package com.giapha.modules.auth.repository;

import com.giapha.modules.auth.entity.User;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

/** findActive...: tài khoản chưa xóa mềm, kể cả khi đang bị khóa. */
public interface UserRepository extends JpaRepository<User, UUID> {

    @Query("select u from User u where u.email = :email and u.deletedAt is null")
    Optional<User> findActiveByEmail(String email);

    @Query("select u from User u where u.id = :id and u.deletedAt is null")
    Optional<User> findActiveById(UUID id);

    @Query("select u.id as id, u.fullName as fullName from User u where u.id in :ids and u.deletedAt is null")
    List<NameView> findNamesByIds(Collection<UUID> ids);

    @Query("select u.id as id, u.email as email, u.phone as phone from User u "
            + "where u.id in :ids and u.deletedAt is null")
    List<ContactView> findContactsByIds(Collection<UUID> ids);

    interface NameView {

        UUID getId();

        String getFullName();
    }

    interface ContactView {

        UUID getId();

        String getEmail();

        String getPhone();
    }
}
