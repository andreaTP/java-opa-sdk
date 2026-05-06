package io.github.open_policy_agent.opa.benchmarks;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.styra.opa.wasm.OpaPolicy;
import io.github.open_policy_agent.opa.ast.types.RegoObject;
import io.github.open_policy_agent.opa.bundle.Bundle;
import io.github.open_policy_agent.opa.ir.PolicyReader;
import io.github.open_policy_agent.opa.ir.policy.Policy;
import io.github.open_policy_agent.opa.rego.Engine;
import io.github.open_policy_agent.opa.storage.InMem;
import io.github.open_policy_agent.opa.storage.Store;
import org.openjdk.jmh.annotations.*;
import org.openjdk.jmh.infra.Blackhole;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.ServiceLoader;
import java.util.concurrent.TimeUnit;

@BenchmarkMode({Mode.Throughput, Mode.AverageTime})
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Warmup(iterations = 3, time = 3)
@Measurement(iterations = 5, time = 3)
@Fork(2)
@State(Scope.Benchmark)
public class OpaEvalBenchmark {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final PolicyReader POLICY_READER =
            ServiceLoader.load(PolicyReader.class).findFirst().orElseThrow();

    @Param({"rbac", "abac"})
    private String policyName;

    private Engine.PreparedQuery irQuery;
    private OpaPolicy wasmPolicy;
    private JsonNode inputJson;
    private String inputString;

    @Setup(Level.Trial)
    public void setup() throws Exception {
        String entrypoint;
        String inputRaw;

        if ("rbac".equals(policyName)) {
            entrypoint = "rbac/allow";
            inputRaw = "{\"user\":\"bob\",\"action\":\"write\",\"resource\":\"reports\"}";
        } else {
            entrypoint = "abac/decision";
            inputRaw = "{\"user\":\"alice\",\"action\":\"read\",\"resource\":\"doc1\"}";
        }

        inputJson = MAPPER.readTree(inputRaw);
        inputString = inputRaw;

        setupIr(entrypoint);
        setupWasm(entrypoint);

        sanityCheck();
    }

    private void setupIr(String entrypoint) throws IOException {
        try (InputStream planStream = resource(policyName + "-plan.json")) {
            Policy policy = POLICY_READER.read(planStream);
            JsonNode dataNode = MAPPER.readTree(resource(policyName + "-data.json"));
            RegoObject data = MAPPER.treeToValue(dataNode, RegoObject.class);

            Store store = new InMem();
            Bundle bundle = new Bundle.Builder().withIrPolicy(policy).build();
            store.write(entrypoint, bundle, data);

            Engine engine = new Engine.Builder()
                    .withStore(store)
                    .withEntrypoint(entrypoint)
                    .build();
            irQuery = engine.prepareForEvaluation().build();
        }
    }

    private void setupWasm(String entrypoint) throws Exception {
        try (InputStream wasmStream = resource(policyName + "-policy.wasm")) {
            wasmPolicy = OpaPolicy.builder()
                    .withPolicy(wasmStream)
                    .build();
        }

        try (InputStream dataStream = resource(policyName + "-data.json")) {
            String dataStr = new String(dataStream.readAllBytes());
            wasmPolicy.data(dataStr);
        }

        wasmPolicy.entrypoint(entrypoint);
    }

    private void sanityCheck() throws IOException {
        List<JsonNode> irResult = irQuery.eval(inputJson);
        if (irResult.isEmpty()) {
            throw new IllegalStateException("IR eval returned empty result for " + policyName);
        }

        String wasmResult = wasmPolicy.evaluate(inputString);
        if (wasmResult == null || wasmResult.isEmpty()) {
            throw new IllegalStateException("Wasm eval returned empty result for " + policyName);
        }

        System.out.println("");
        System.out.println("[sanity] " + policyName + " IR result:   " + irResult.get(0));
        System.out.println("[sanity] " + policyName + " Wasm result: " + wasmResult);
    }

    @Benchmark
    public void irEval(Blackhole bh) throws IOException {
        bh.consume(irQuery.eval(inputJson));
    }

    @Benchmark
    public void wasmEval(Blackhole bh) {
        bh.consume(wasmPolicy.evaluate(inputString));
    }

    private InputStream resource(String name) {
        InputStream is = getClass().getClassLoader().getResourceAsStream("policies/" + name);
        if (is == null) {
            throw new IllegalStateException("Resource not found: policies/" + name);
        }
        return is;
    }
}
