package kz.eventticketing.identity.web;

import kz.eventticketing.identity.domain.User;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Component;

@Component
public class UserMapper {

    public UserResponse toResponse(User user) {
        return new UserResponse(user.getId(), user.getEmail(), user.getFullName(),
                user.roles().stream().sorted().toList(), user.getCreatedAt());
    }

    public PageResponse<UserResponse> toPage(Page<User> page) {
        return new PageResponse<>(page.getContent().stream().map(this::toResponse).toList(),
                page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages());
    }
}
