package ma.emsi.credit.repository;

import ma.emsi.credit.entity.TelegramLink;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TelegramLinkRepository extends JpaRepository<TelegramLink, Long> {
    Optional<TelegramLink> findByCode(String code);
    Optional<TelegramLink> findFirstByChatId(String chatId);
    List<TelegramLink> findAllByChatId(String chatId);
}