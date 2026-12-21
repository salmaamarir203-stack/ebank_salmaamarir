package com.ma.ebankservice.service;

import com.ma.ebankservice.clients.CustomerRestClient;
import com.ma.ebankservice.entities.BankAccount;
import com.ma.ebankservice.model.Customer;
import com.ma.ebankservice.repository.BankAccountRepository;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import java.util.Map;

import java.util.Date;
import java.util.List;
import java.util.UUID;

@Service
public class BankAccountService {

    private final BankAccountRepository repo;
    private final CustomerRestClient customerClient;

    public BankAccountService(BankAccountRepository repo, CustomerRestClient customerClient) {
        this.repo = repo;
        this.customerClient = customerClient;
    }

    @Tool(description = "Liste tous les comptes bancaires")
    public List<BankAccount> getAllBankAccounts() {
        List<BankAccount> accounts = repo.findAll();
        accounts.forEach(a -> a.setCustomer(customerClient.getCustomerById(a.getCustomerId())));
        return accounts;
    }

    @Tool(description = "Recherche un compte bancaire par son identifiant")
    public BankAccount getBankAccountById(@ToolParam(description = "Identifiant du compte") String id) {
        BankAccount account = repo.findById(id)
                .orElseThrow(() -> new RuntimeException("Account not found"));
        Customer customer = customerClient.getCustomerById(account.getCustomerId());
        account.setCustomer(customer);
        return account;
    }

    @Tool(description = "Liste les comptes bancaires d'un client")
    public List<BankAccount> getAccountsByCustomerId(@ToolParam(description = "Identifiant du client") Long customerId) {
        return repo.findByCustomerId(customerId);
    }

    @Tool(description = "Cree un nouveau compte bancaire")
    public BankAccount addBankAccount(
            @ToolParam(description = "Solde initial") double balance,
            @ToolParam(description = "Type du compte: CURRENT_ACCOUNT ou SAVING_ACCOUNT") String type,
            @ToolParam(description = "Identifiant du client") Long customerId) {
        BankAccount account = BankAccount.builder()
                .balance(balance)
                .type(type)
                .customerId(customerId)
                .build();
        return saveBankAccount(account);
    }

    public BankAccount saveBankAccount(BankAccount account) {
        try {
            customerClient.getCustomerById(account.getCustomerId());
        } catch (Exception e) {
            throw new RuntimeException(e.getMessage());
        }
        account.setId(UUID.randomUUID().toString());
        account.setCreatedAt(new Date());
        return repo.save(account);
    }

    private static final String CREDIT_URL = "http://localhost:8059";
    private static final String CREDIT_KEY = "ebank-secret-2026";

    @Tool(description = "Depose une demande de credit pour le client lie a un chat Telegram. A appeler UNIQUEMENT apres la confirmation explicite du client.")
    public String deposerDemandeCredit(
            @ToolParam(description = "Identifiant du chat Telegram") String chatId,
            @ToolParam(description = "Montant du credit en MAD") double montant,
            @ToolParam(description = "Duree du credit en mois") int dureeMois) {
        Map<?, ?> r = RestClient.create().post()
                .uri(CREDIT_URL + "/internal/credits")
                .header("X-Internal-Key", CREDIT_KEY)
                .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                .body(Map.of("chatId", chatId, "montant", montant, "dureeMois", dureeMois))
                .retrieve()
                .body(Map.class);
        return "Demande enregistrée. Référence : " + r.get("reference") + ", statut : " + r.get("statut");
    }
    @Tool(description = "Consulte le statut des demandes de credit du client lie a un chat Telegram.")
    public String consulterMesDemandes(
            @ToolParam(description = "Identifiant du chat Telegram") String chatId) {
        java.util.List<?> l = RestClient.create().get()
                .uri(CREDIT_URL + "/internal/credits/mine?chatId={c}", chatId)
                .header("X-Internal-Key", CREDIT_KEY)
                .retrieve()
                .body(java.util.List.class);
        if (l == null || l.isEmpty()) {
            return "Aucune demande.";
        }
        StringBuilder sb = new StringBuilder();
        for (Object o : l) {
            Map<?, ?> d = (Map<?, ?>) o;
            sb.append(d.get("reference")).append(" | ").append(d.get("montant")).append(" MAD | ")
              .append(d.get("dureeMois")).append(" mois | ").append(d.get("statut"));
            Object motif = d.get("motifDecision");
            if (motif != null && !motif.toString().isBlank()) {
                sb.append(" | motif : ").append(motif);
            }
            sb.append("\n");
        }
        return sb.toString();
    }}
