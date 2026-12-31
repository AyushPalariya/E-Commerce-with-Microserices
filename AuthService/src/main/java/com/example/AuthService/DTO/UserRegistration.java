package com.example.AuthService.DTO;

import com.example.AuthService.Entities.Role;
import lombok.AllArgsConstructor;
import lombok.Data;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

import java.time.LocalDateTime;

@Data
@AllArgsConstructor
public class UserRegistration {
    private Long id;
    @NotBlank(message = "Name is required")
    private String name;
    @NotBlank(message = "Password is required")
    private String password;
    @NotBlank(message = "Email is required")
    @Email(message = "Email must be valid")
    private String email;
    @NotBlank(message = "Phone number is required")
    private String phone_no;
    private Boolean enable;
    private Role role;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

}
