package com.groupbuy.user;

public record UserDto(Long id, String fullName, String email, String phone, Role role) {
    public static UserDto from(User u) {
        return new UserDto(u.getId(), u.getFullName(), u.getEmail(), u.getPhone(), u.getRole());
    }
}
