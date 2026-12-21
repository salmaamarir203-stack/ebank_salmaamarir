package ma.emsi.credit.service;

import lombok.RequiredArgsConstructor;
import ma.emsi.credit.entity.TelegramLink;
import ma.emsi.credit.repository.TelegramLinkRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.security.SecureRandom;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class TelegramLinkService {

    private final TelegramLinkRepository repository;
    private final SecureRandom random = new SecureRandom();

    public String genererCode(String customerId) {
        TelegramLink l = new TelegramLink();
        l.setCustomerId(customerId);
        l.setCode(String.format("%06d", random.nextInt(1_000_000)));
        l.setExpiration(LocalDateTime.now().plusMinutes(10));
        return repository.save(l).getCode();
    }

    @Transactional
    public void lier(String code, String chatId) {
        TelegramLink l = repository.findByCode(code)
                .filter(x -> x.getExpiration().isAfter(LocalDateTime.now()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Code invalide ou expiré"));
        repository.deleteAll(repository.findAllByChatId(chatId));
        l.setChatId(chatId);
        l.setCode(null);
        repository.save(l);
    }

    public String customerDe(String chatId) {
        return repository.findFirstByChatId(chatId)
                .map(TelegramLink::getCustomerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Compte Telegram non lié"));
    }
}