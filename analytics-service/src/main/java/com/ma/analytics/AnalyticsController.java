package com.ma.analytics;

import org.apache.kafka.streams.KafkaStreams;
import org.apache.kafka.streams.StoreQueryParameters;
import org.apache.kafka.streams.kstream.Windowed;
import org.apache.kafka.streams.state.KeyValueIterator;
import org.apache.kafka.streams.state.QueryableStoreTypes;
import org.apache.kafka.streams.state.ReadOnlyWindowStore;
import org.springframework.kafka.config.StreamsBuilderFactoryBean;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
public class AnalyticsController {

    private final StreamsBuilderFactoryBean factory;

    public AnalyticsController(StreamsBuilderFactoryBean factory) {
        this.factory = factory;
    }

    @GetMapping("/api/analytics/stats")
    public Map<String, Object> stats() {
        List<Map<String, Object>> rows = new ArrayList<>();
        long count = 0;
        double debit = 0;
        double credit = 0;
        KafkaStreams ks = factory.getKafkaStreams();
        if (ks != null && ks.state() == KafkaStreams.State.RUNNING) {
            try {
                ReadOnlyWindowStore<String, AccountStats> store = ks.store(
                        StoreQueryParameters.fromNameAndType(StreamsTopology.STORE,
                                QueryableStoreTypes.<String, AccountStats>windowStore()));
                try (KeyValueIterator<Windowed<String>, AccountStats> it = store.all()) {
                    while (it.hasNext()) {
                        var kv = it.next();
                        Map<String, Object> r = new LinkedHashMap<>();
                        r.put("accountId", kv.key.key());
                        r.put("windowStart", kv.key.window().startTime().toString());
                        r.put("windowEnd", kv.key.window().endTime().toString());
                        r.put("count", kv.value.count);
                        r.put("totalDebit", kv.value.totalDebit);
                        r.put("totalCredit", kv.value.totalCredit);
                        rows.add(r);
                        count += kv.value.count;
                        debit += kv.value.totalDebit;
                        credit += kv.value.totalCredit;
                    }
                }
            } catch (Exception e) {
                // store pas encore pret : on renvoie une liste vide
            }
        }
        rows.sort(Comparator.comparing((Map<String, Object> r) -> (String) r.get("windowStart")).reversed());
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("totals", Map.of("count", count, "totalDebit", debit, "totalCredit", credit));
        out.put("rows", rows);
        return out;
    }
}