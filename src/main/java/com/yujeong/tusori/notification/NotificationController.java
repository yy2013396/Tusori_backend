package com.yujeong.tusori.notification;

import com.yujeong.tusori.auth.AuthSupport;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/springboot/notification")
public class NotificationController {

    private final AuthSupport auth;
    private final NotificationService service;

    @GetMapping({"", "/"})
    public NotificationService.Status status(
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        return service.status(auth.getUserId(authorization));
    }

    @GetMapping("/history")
    public List<NotificationService.History> history(
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        return service.history(auth.getUserId(authorization));
    }

    @PatchMapping("/{id}/read")
    public NotificationService.History markRead(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable Long id) {
        return service.markRead(auth.getUserId(authorization), id);
    }
}
