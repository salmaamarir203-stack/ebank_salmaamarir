package ma.emsi.releves;

import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.YearMonth;

@Service
public class ReleveJobService {
    private final JobOperator operator;
    private final Job job;

    public ReleveJobService(JobOperator operator, Job releveJob) {
        this.operator = operator;
        this.job = releveJob;
    }

    public synchronized String lancer(String mois) throws Exception {
        YearMonth.parse(mois); // format AAAA-MM
        JobExecution execution = operator.start(job, new JobParametersBuilder()
                .addString("mois", mois)
                .addLong("lancement", System.currentTimeMillis())
                .toJobParameters());
        return execution.getStatus().name();
    }

    @Scheduled(cron = "${releves.cron}")
    public void mensuel() throws Exception {
        lancer(YearMonth.now().minusMonths(1).toString());
    }
}
