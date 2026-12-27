package ma.emsi.releves;

import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.infrastructure.item.ItemProcessor;
import org.springframework.batch.infrastructure.item.ItemWriter;
import org.springframework.batch.infrastructure.item.support.ListItemReader;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.web.client.RestClient;

import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;

@Configuration
public class BatchConfig {

    public record Compte(String id, Long customerId) {}
    public record Operation(String id, String type, double amount, double balanceAfter, String createdAt) {}
    public record CompteMois(Compte compte, List<Operation> operations) {}

    // Lecture : les comptes ayant au moins une operation dans le mois
    @Bean
    @StepScope
    public ListItemReader<CompteMois> releveReader(@Value("#{jobParameters['mois']}") String mois,
                                                  @Value("${ebank.url}") String url) {
        YearMonth periode = YearMonth.parse(mois);
        RestClient client = RestClient.create(url);
        List<Compte> comptes = client.get().uri("/accounts").retrieve()
                .body(new ParameterizedTypeReference<List<Compte>>() {});
        List<CompteMois> items = comptes.stream().map(c -> {
            List<Operation> ops = client.get().uri("/accounts/{id}/operations", c.id()).retrieve()
                    .body(new ParameterizedTypeReference<List<Operation>>() {});
            return new CompteMois(c, ops.stream()
                    .filter(o -> YearMonth.from(Instant.parse(o.createdAt()).atZone(ZoneId.systemDefault()))
                            .equals(periode))
                    .sorted(Comparator.comparing((Operation o) -> Instant.parse(o.createdAt())))
                    .toList());
        }).filter(i -> !i.operations().isEmpty()).toList();
        return new ListItemReader<>(items);
    }

    // Traitement : totaux et soldes. Retourne null si le releve existe deja.
    @Bean
    @StepScope
    public ItemProcessor<CompteMois, Releve> releveProcessor(@Value("#{jobParameters['mois']}") String mois,
                                                             ReleveRepository repository) {
        return item -> {
            if (repository.existsByAccountIdAndMois(item.compte().id(), mois)) {
                return null;
            }
            Releve r = new Releve();
            r.setAccountId(item.compte().id());
            r.setCustomerId(item.compte().customerId());
            r.setMois(mois);
            Operation premiere = item.operations().get(0);
            r.setSoldeOuverture(arrondi(premiere.balanceAfter()
                    + ("DEBIT".equals(premiere.type()) ? premiere.amount() : -premiere.amount())));
            r.setSoldeCloture(arrondi(item.operations().get(item.operations().size() - 1).balanceAfter()));
            for (Operation o : item.operations()) {
                if ("DEBIT".equals(o.type())) {
                    r.setTotalDebit(arrondi(r.getTotalDebit() + o.amount()));
                } else {
                    r.setTotalCredit(arrondi(r.getTotalCredit() + o.amount()));
                }
                r.getLignes().add(new Releve.Ligne(o.createdAt(), o.type(), o.amount(), arrondi(o.balanceAfter())));
            }
            return r;
        };
    }

    private static double arrondi(double v) {
        return Math.round(v * 100) / 100.0;
    }

    // Ecriture : la contrainte unique (compte, mois) interdit les doublons
    @Bean
    public ItemWriter<Releve> releveWriter(ReleveRepository repository) {
        return chunk -> repository.saveAll(chunk.getItems());
    }

    @Bean
    public Step releveStep(JobRepository jobRepository, PlatformTransactionManager tm,
                           ListItemReader<CompteMois> releveReader,
                           ItemProcessor<CompteMois, Releve> releveProcessor,
                           ItemWriter<Releve> releveWriter) {
        return new StepBuilder("releveStep", jobRepository)
                .<CompteMois, Releve>chunk(10)
                .transactionManager(tm)
                .reader(releveReader)
                .processor(releveProcessor)
                .writer(releveWriter)
                .build();
    }

    @Bean
    public Job releveJob(JobRepository jobRepository, Step releveStep) {
        return new JobBuilder("releveJob", jobRepository).start(releveStep).build();
    }
}
