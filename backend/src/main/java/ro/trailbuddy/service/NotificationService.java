package ro.trailbuddy.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.trailbuddy.config.ApiException;
import ro.trailbuddy.dto.PageDto;
import ro.trailbuddy.dto.UserDtos.*;
import ro.trailbuddy.entity.*;
import ro.trailbuddy.repository.NotificationRepository;
import ro.trailbuddy.security.AuthUser;

import java.time.Clock;

@Service
@RequiredArgsConstructor
@Transactional
public class NotificationService {
    private final NotificationRepository notifications;
    private final Clock clock;

    public void notify(User recipient, NotificationType type, User actor, String message,
                       String referenceType, Long referenceId) {
        Notification n = new Notification();
        n.setRecipient(recipient);
        n.setType(type);
        n.setActor(actor);
        n.setMessage(message.length() > 500 ? message.substring(0, 499) + "…" : message);
        n.setReferenceType(referenceType);
        n.setReferenceId(referenceId);
        n.setCreatedAt(clock.instant());
        notifications.save(n);
    }

    @Transactional(readOnly = true)
    public NotificationsDto list(AuthUser me, int page, int size) {
        Page<Notification> found = notifications
                .findByRecipientIdOrderByCreatedAtDescIdDesc(me.id(), PageRequest.of(page, size));
        return new NotificationsDto(notifications.countByRecipientIdAndReadAtIsNull(me.id()),
                PageDto.of(found, found.stream().map(NotificationDto::of).toList()));
    }

    public void markRead(AuthUser me, Long id) {
        Notification n = notifications.findByIdAndRecipientId(id, me.id())
                .orElseThrow(() -> ApiException.notFound("Notification"));
        if (n.getReadAt() == null) {
            n.setReadAt(clock.instant());
        }
    }

    public void markAllRead(AuthUser me) {
        notifications.markAllRead(me.id(), clock.instant());
    }
}
