# Benchmarks

JMH benchmarks comparing the IR evaluator (`java-opa-sdk`) against the Wasm evaluator (`opa-java-wasm`).

## Running

```bash
./gradlew :benchmarks:run
```

Run a single policy:

```bash
--args="-wi 3 -i 5 -f 2 -p policyName=rbac"
```

## Policies

- **rbac** - Role-based access control with user-role lookup and role-permission iteration
- **abac** - Attribute-based access control with grant matching and blacklist checking

## Recompiling policies

Requires the `opa` CLI. From the `benchmarks/src/main/resources/policies/` directory:

```bash
opa build -t plan -e rbac/allow rbac.rego -o rbac-plan.tar.gz
tar xzf rbac-plan.tar.gz plan.json && mv plan.json rbac-plan.json && rm rbac-plan.tar.gz

opa build -t wasm -e rbac/allow rbac.rego -o rbac-wasm.tar.gz
tar xzf rbac-wasm.tar.gz policy.wasm && mv policy.wasm rbac-policy.wasm && rm rbac-wasm.tar.gz
```

Same for `abac` (use `-e abac/decision`).
