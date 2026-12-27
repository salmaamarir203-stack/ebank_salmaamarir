package com.ma.ebankservice.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ma.ebankservice.entities.BankAccount;
import com.ma.ebankservice.entities.Operation;
import com.ma.ebankservice.repository.BankAccountRepository;
import com.ma.ebankservice.repository.OperationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

@Service
public class OperationService {

    private static final Logger log = LoggerFactory.getLogger(OperationService.class);
    public static final String TOPIC = "bank-operations";

    private final BankAccountRepository accounts;
    private final OperationRepository operations;
    private final KafkaTemplate<String, String> kafka;
    private final ObjectMapper mapper;
    private final Random random = new Random();

    public OperationService(BankAccountRepository accounts, OperationRepository operations,
                            KafkaTemplate<String, String> kafka, ObjectMapper mapper) {
        this.accounts = accounts;
        this.operations = operations;
        this.kafka = kafka;
        this.mapper = mapper;
    }

    public synchronized Operation record(String accountId, String type, double amount) {
        String t = type == null ? "" : type.trim().toUpperCase();
        if (!t.equals("DEBIT") && !t.equals("CREDIT")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "type doit etre DEBIT ou CREDIT");
        }
        if (amount <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "montant doit etre positif");
        }
        BankAccount acc = accounts.findById(accountId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "compte introuvable"));
        if (t.equals("DEBIT") && acc.getBalance() < amount) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "solde insuffisant");
        }
        acc.setBalance(t.equals("DEBIT") ? acc.getBalance() - amount : acc.getBalance() + amount);
        accounts.save(acc);

        Operation op = operations.save(Operation.builder()
                .id(UUID.randomUUID().toString())
                .accountId(accountId)
                .type(t)
                .amount(amount)
                .balanceAfter(acc.getBalance())
                .createdAt(Instant.now())
                .build());

        publish(op);
        return op;
    }

    private void publish(Operation op) {
        try {
            String json = mapper.writeValueAsString(Map.of(
                    "operationId", op.getId(),
                    "accountId", op.getAccountId(),
                    "type", op.getType(),
                    "amount", op.getAmount(),
                    "balanceAfter", op.getBalanceAfter(),
                    "occurredAt", op.getCreatedAt().toString()));
            kafka.send(TOPIC, op.getAccountId(), json);
            log.info("Evenement publie sur {} : {} {} sur {}", TOPIC, op.getType(), op.getAmount(), op.getAccountId());
        } catch (Exception e) {
            // l'operation reste enregistree meme si Kafka est indisponible
            log.warn("Publication Kafka impossible : {}", e.getMessage());
        }
    }

    // Donnees fictives datees d'un mois passe (demonstration des releves), sans toucher au solde actuel
    public synchronized int demo(String mois) {
        YearMonth periode = YearMonth.parse(mois);
        if (!periode.isBefore(YearMonth.now())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "choisir un mois passe");
        }
        Instant debut = periode.atDay(1).atStartOfDay(ZoneId.systemDefault()).toInstant();
        Instant fin = periode.plusMonths(1).atDay(1).atStartOfDay(ZoneId.systemDefault()).toInstant();
        int done = 0;
        for (BankAccount a : accounts.findAll()) {
            List<Operation> ops = operations.findByAccountIdOrderByCreatedAtDesc(a.getId());
            if (ops.stream().anyMatch(o -> !o.getCreatedAt().isBefore(debut) && o.getCreatedAt().isBefore(fin))) {
                continue;
            }
            // solde a la fin du mois = solde juste avant la premiere operation posterieure
            double solde = a.getBalance();
            for (Operation o : ops) { // de la plus recente a la plus ancienne
                if (!o.getCreatedAt().isBefore(fin)) {
                    solde = o.getBalanceAfter() + (o.getType().equals("DEBIT") ? o.getAmount() : -o.getAmount());
                }
            }
            for (int i = 3; i >= 0; i--) {
                String type = i % 2 == 0 ? "DEBIT" : "CREDIT";
                double amount = 20 + random.nextInt(130);
                operations.save(Operation.builder()
                        .id(UUID.randomUUID().toString())
                        .accountId(a.getId())
                        .type(type)
                        .amount(amount)
                        .balanceAfter(solde)
                        .createdAt(debut.plusSeconds(86400L * (3 + i * 6)))
                        .build());
                solde += type.equals("DEBIT") ? amount : -amount;
                done++;
            }
        }
        return done;
    }

    public List<Operation> byAccount(String accountId) {
        return operations.findByAccountIdOrderByCreatedAtDesc(accountId);
    }

    public int simulate(int count) {
        List<BankAccount> all = accounts.findAll();
        if (all.isEmpty()) {
            return 0;
        }
        int done = 0;
        for (int i = 0; i < count; i++) {
            BankAccount a = all.get(random.nextInt(all.size()));
            double amount = 50 + random.nextInt(1950);
            String type = random.nextBoolean() ? "DEBIT" : "CREDIT";
            BankAccount fresh = accounts.findById(a.getId()).orElse(a);
            if (type.equals("DEBIT") && fresh.getBalance() < amount) {
                type = "CREDIT";
            }
            record(a.getId(), type, amount);
            done++;
        }
        return done;
    }
}