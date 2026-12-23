package com.groupbuy.auth;

import com.groupbuy.user.UserDto;

public record AuthResponse(String token, String tokenType, long expiresInMinutes, UserDto user) {
}
