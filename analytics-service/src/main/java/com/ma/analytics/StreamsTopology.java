package com.ma.analytics;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.kafka.common.serialization.Serdes;
import org.apache.kafka.common.utils.Bytes;
import org.apache.kafka.streams.StreamsBuilder;
import org.apache.kafka.streams.kstream.Consumed;
import org.apache.kafka.streams.kstream.Grouped;
import org.apache.kafka.streams.kstream.KStream;
import org.apache.kafka.streams.kstream.Materialized;
import org.apache.kafka.streams.kstream.TimeWindows;
import org.apache.kafka.streams.state.WindowStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.EnableKafkaStreams;
import org.springframework.kafka.support.serializer.JsonSerde;

import java.time.Duration;

@Configuration
@EnableKafkaStreams
public class StreamsTopology {

    private static final Logger log = LoggerFactory.getLogger(StreamsTopology.class);
    public static final String TOPIC = "bank-operations";
    public static final String STORE = "account-stats-store";

    @Bean
    public KStream<String, String> operationsStream(StreamsBuilder builder, ObjectMapper mapper) {
        JsonSerde<OperationEvent> eventSerde =
                new JsonSerde<>(OperationEvent.class, mapper).noTypeInfo().ignoreTypeHeaders();
        JsonSerde<AccountStats> statsSerde =
                new JsonSerde<>(AccountStats.class, mapper).noTypeInfo().ignoreTypeHeaders();

        KStream<String, String> raw = builder.stream(TOPIC, Consumed.with(Serdes.String(), Serdes.String()));

        raw.mapValues(v -> parse(mapper, v))
                .filter((k, v) -> v != null)
                .groupBy((k, v) -> v.accountId(), Grouped.with(Serdes.String(), eventSerde))
                .windowedBy(TimeWindows.ofSizeWithNoGrace(Duration.ofMinutes(1)))
                .aggregate(
                        AccountStats::new,
                        (key, ev, agg) -> {
                            agg.count++;
                            if ("DEBIT".equals(ev.type())) {
                                agg.totalDebit += ev.amount();
                            } else {
                                agg.totalCredit += ev.amount();
                            }
                            return agg;
                        },
                        Materialized.<String, AccountStats, WindowStore<Bytes, byte[]>>as(STORE)
                                .withKeySerde(Serdes.String())
                                .withValueSerde(statsSerde));
        return raw;
    }

    private static OperationEvent parse(ObjectMapper mapper, String json) {
        try {
            return mapper.readValue(json, OperationEvent.class);
        } catch (Exception e) {
            log.warn("Evenement ignore (JSON invalide) : {}", e.getMessage());
            return null;
        }
    }
}