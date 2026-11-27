# Transaction Graph Node Explorer

A Spring Boot REST service for exploring a hierarchical graph of nodes, where each node holds transactions.
Given a node id it returns the node's details, its level, its ancestors, its children and their transactions,
plus a nested children tree, per-level totals and filtered child transactions.

## Versions

| Tool        | Version |
|-------------|---------|
| Java        | 17      |
| Spring Boot | 3.5.16  |
| Maven       | 3.x     |
| Lombok      | managed by Spring Boot (needs annotation processing enabled in the IDE) |
| springdoc-openapi | 2.8.13 |

## How to run

```bash
mvn spring-boot:run
```

or build a jar and run it:

```bash
mvn clean package
java -jar target/transaction-graph-explorer-1.0-SNAPSHOT.jar
```

The app starts on `http://localhost:8080` and logs `Loaded 20 graph nodes from transactions-graph-nodes.json`.

In IntelliJ: open the project, load Maven changes, and run `org.example.Application`.

The dataset is `src/main/resources/transactions-graph-nodes.json`.

## Tests

```bash
mvn test
```

39 tests:

| Test class | What it covers |
|------------|----------------|
| `GraphNodeServiceTest` | Unit tests on a small hand-made graph: level, parentChain order, direct children, next-level transactions, orphans, 404, `maxDepth` tree and depth limit, cycles (up, self-parent, down), exact per-level totals, filters |
| `GraphNodeRepositoryTest` | Loads the real JSON: node count, lookups, child order, orphan, `BigDecimal`/`Instant` parsing, read-only lists |
| `NodeMapperTest` | Every transaction field is copied from the model to the API DTO |
| `GraphNodeControllerTest` | HTTP layer with a mocked service (`@WebMvcTest`): JSON field names, default `maxDepth`, 400/404/500 error bodies, validation stops bad input before the service |
| `ApplicationIntegrationTest` | Whole app with real data: N4, orphan N19, aggregates, `/actuator/health`, `/v3/api-docs` |

The log line `ERROR ... Data error: Cycle detected` during the tests is expected: it comes from the test that checks cycles return 500.

## API docs (Swagger) and health

| URL | What |
|-----|------|
| `http://localhost:8080/swagger-ui.html` | Swagger UI: browse and try every endpoint |
| `http://localhost:8080/v3/api-docs` | OpenAPI 3 description (JSON) |
| `http://localhost:8080/actuator/health` | `UP`/`DOWN`, including a `graphData` check with the number of nodes loaded |
| `http://localhost:8080/actuator/info` | App name, version and Java version |

Health details are shown to everyone (`show-details=always`) to make the demo easy to read; a real deployment would use `when-authorized`.

## Endpoints

| Method | URL | Purpose |
|--------|-----|---------|
| GET | `/api/graph/nodes/{id}` | Node details, level, parentChain, children, transactions, next-level transactions |
| GET | `/api/graph/nodes/{id}?maxDepth=N` | Same, plus a nested `childrenTree` N levels deep (1–5) |
| GET | `/api/graph/nodes/{id}/level-aggregates` | Per-level totals for the node's whole subtree |
| GET | `/api/graph/nodes/{id}/children-transactions` | Child transactions filtered by `minAmount`, `maxAmount`, `txnType` |

### 1. Node details: `GET /api/graph/nodes/{id}`

```bash
curl http://localhost:8080/api/graph/nodes/N4
```

```json
{
  "id": "N4", "parentId": "N2", "name": "Node 4", "accountNumber": "ACC1004",
  "level": 2,
  "isRoot": false,
  "isLeaf": false,
  "parentChain": [
    { "id": "N1", "parentId": null, "name": "Node 1", "accountNumber": "ACC1001" },
    { "id": "N2", "parentId": "N1", "name": "Node 2", "accountNumber": "ACC1002" }
  ],
  "children": [
    { "id": "N8", "parentId": "N4", "name": "Node 8", "accountNumber": "ACC1008" },
    { "id": "N9", "parentId": "N4", "name": "Node 9", "accountNumber": "ACC1009" }
  ],
  "transactions": [ { "txnId": "T16", "direction": "DEBIT", "txnType": "SALARY", "amount": 1800.0, ... } ],
  "nextLevelTransactions": {
    "N8": [ ... ],
    "N9": [ ... ]
  }
}
```

- `parentChain` is ordered from the root down to the direct parent.
- `children` holds direct children only.
- `nextLevelTransactions` holds the direct children's transactions, grouped by child id.

Orphan node (its parent `N99` is not in the dataset):

```bash
curl http://localhost:8080/api/graph/nodes/N19
# "level": 0, "isRoot": true, "isLeaf": true, "parentChain": []
```

### 2. Children tree: `?maxDepth=N`

```bash
curl "http://localhost:8080/api/graph/nodes/N1?maxDepth=3"
```

Adds a `childrenTree` alongside the flat `children` list:

```json
"childrenTree": [
  { "id": "N2", "name": "Node 2", "accountNumber": "ACC1002", "level": 1, "transactionCount": 5,
    "children": [
      { "id": "N4", "level": 2, "transactionCount": 5,
        "children": [ { "id": "N8", "level": 3, "children": [] }, { "id": "N9", "level": 3, "children": [] } ] },
      ...
    ] },
  ...
]
```

- `maxDepth=1` (the default) means direct children only; `childrenTree` is then left out because it would repeat `children`.
- `maxDepth` must be between 1 and 5.

### 3. Per-level totals: `GET /api/graph/nodes/{id}/level-aggregates`

```bash
curl http://localhost:8080/api/graph/nodes/N1/level-aggregates
```

```json
{
  "id": "N1", "name": "Node 1", "level": 0,
  "levels": [
    { "level": 0, "nodeCount": 1, "transactionCount": 5,  "totalAmount": 5750.0,   "creditAmount": 3450.0,  "debitAmount": 2300.0,  "netAmount": 1150.0 },
    { "level": 1, "nodeCount": 2, "transactionCount": 10, "totalAmount": 15250.0,  "creditAmount": 7750.0,  "debitAmount": 7500.0,  "netAmount": 250.0 },
    { "level": 2, "nodeCount": 4, "transactionCount": 20, "totalAmount": 45500.0,  "creditAmount": 23000.0, "debitAmount": 22500.0, "netAmount": 500.0 },
    { "level": 3, "nodeCount": 6, "transactionCount": 30, "totalAmount": 105750.0, "creditAmount": 53250.0, "debitAmount": 52500.0, "netAmount": 750.0 }
  ]
}
```

### 4. Filtered child transactions: `GET /api/graph/nodes/{id}/children-transactions`

All filters are optional and combined with AND.

| Parameter | Meaning |
|-----------|---------|
| `minAmount` | amount >= minAmount |
| `maxAmount` | amount <= maxAmount |
| `txnType` | one of `POS`, `ATM`, `TRANSFER`, `SALARY` (case-insensitive) |

```bash
curl "http://localhost:8080/api/graph/nodes/N1/children-transactions?txnType=POS&minAmount=1000"
```

```json
{
  "id": "N1", "parentId": null, "name": "Node 1", "accountNumber": "ACC1001", "level": 0,
  "matchCount": 3,
  "childTransactions": {
    "N2": [ { "txnId": "T6",  "txnType": "POS", "amount": 1300.0, ... },
            { "txnId": "T10", "txnType": "POS", "amount": 1500.0, ... } ],
    "N3": [ { "txnId": "T14", "txnType": "POS", "amount": 1700.0, ... } ]
  }
}
```

## Errors

Every error has the same shape: `{ "error": "<CODE>", "message": "<explanation>" }`.

| Situation | Status | Example |
|-----------|--------|---------|
| Unknown node id | 404 | `{"error":"NODE_NOT_FOUND","message":"Graph node N999 does not exist"}` |
| `maxDepth` out of range | 400 | `{"error":"INVALID_REQUEST","message":"maxDepth must be between 1 and 5"}` |
| Negative `minAmount` / `maxAmount` | 400 | `{"error":"INVALID_REQUEST","message":"minAmount must be zero or positive"}` |
| Parameter of the wrong type | 400 | `{"error":"INVALID_REQUEST","message":"Parameter 'maxDepth' has invalid value 'abc' (expected int)"}` |
| Unknown `txnType` | 400 | `{"error":"INVALID_REQUEST","message":"txnType must be one of POS, ATM, TRANSFER, SALARY, got 'CASH'"}` |
| `minAmount` > `maxAmount` | 400 | `{"error":"INVALID_REQUEST","message":"minAmount (500) must not be greater than maxAmount (100)"}` |
| Cycle in the data | 500 | `{"error":"CYCLE_DETECTED","message":"Cycle detected while walking up from node N4: node N4 was reached twice"}` |
| Unknown URL | 404 | `{"error":"HTTP_404", ...}` |
| Anything unexpected | 500 | `{"error":"INTERNAL_ERROR","message":"Unexpected server error"}` |

## Assumptions

- **Level**: 0 for a node whose `parentId` is null or points to a node that is not in the dataset (an orphan); otherwise 1 + the parent's level.
- **Orphans**: treated as roots: `level 0`, `parentChain []`, `isRoot true`. `isLeaf` is computed normally.
- **Cycles return 500, not 400.** A cycle means the dataset is broken; the client's request is valid. The manual allows either.
- **`maxDepth`** is accepted from 1 to 5 (the manual says "max = 5"; its "> 10" example contradicts that, so 5 was chosen). Values outside that range return 400.
- **`childrenTree`** is returned in addition to the flat `children` list, and only when `maxDepth > 1`.
- **Level aggregates** cover the *whole* subtree (not limited by `maxDepth`), and include the requested node itself as the first level. Levels are absolute graph levels, not depth relative to the node.
- **`totalAmount`** is the gross sum of all transaction amounts on that level (credits + debits). `creditAmount`, `debitAmount` and `netAmount` (= credit − debit) are given alongside so no information is lost. Sums use `BigDecimal` so they are exact.
- **Money and time types**: `amount` is stored as `BigDecimal` (exact, the standard for money) and `timestamp` as `Instant`. The JSON looks the same as the input; an invalid timestamp in the data file stops the app at startup.
- **Currency**: all transactions in the dataset are INR, so amounts are summed without conversion.
- **Filtered child transactions**: children with no matching transactions are left out of `childTransactions`.
- **Ordering**: nodes are not assumed to be sorted in the file. Children are returned in the order they appear in the file.
- **Bad data at load time**: nodes without an id are skipped; for duplicate ids the first one is kept. Both are logged as warnings.
