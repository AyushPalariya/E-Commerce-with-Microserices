package com.example.UserService.Repository;

import com.example.UserService.Entities.UserProfile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Sort;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepo extends JpaRepository<UserProfile,Long> {

    Optional<UserProfile> findByEmail(String email);

    Page<UserProfile> findByNameContainingIgnoreCaseOrEmailContainingIgnoreCase(
            String name, String email, Pageable pageable);

    Boolean existsByEmail(String email);

    void deleteByEmail(String email);
}
