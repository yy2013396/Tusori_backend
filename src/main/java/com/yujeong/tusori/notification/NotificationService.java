package com.yujeong.tusori.notification;

import com.yujeong.tusori.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository notifications;
    private final UserRepository users;

    @Transactional(readOnly = true)
    public List<History> history(Long userId) {
        validateUser(userId);
        return notifications.findByUserIdOrderByCreatedAtDescIdDesc(userId)
                .stream().map(this::response).toList();
    }

    @Transactional(readOnly = true)
    public Status status(Long userId) {
        validateUser(userId);
        return new Status(notifications.countByUserIdAndReadFalse(userId));
    }

    @Transactional
    public History markRead(Long userId, Long id) {
        users.findByIdForUpdate(userId).orElseThrow(this::unauthorized);
        Notification notification = notifications.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "알림을 찾을 수 없습니다."));
        notification.markRead();
        return response(notification);
    }

    private void validateUser(Long userId) {
        if (!users.existsById(userId)) {
            throw unauthorized();
        }
    }

    private ResponseStatusException unauthorized() {
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "회원 정보를 확인할 수 없습니다.");
    }

    private History response(Notification notification) {
        return new History(notification.getId(), notification.getContent(),
                notification.isRead(), notification.getCreatedAt());
    }

    public record History(Long id, String content, boolean read, Instant createdAt) {}
    public record Status(long unreadCount) {}
}
