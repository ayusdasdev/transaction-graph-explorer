# Design

## Layers

```
controller/  GraphNodeController     HTTP only: maps URLs and query params to service calls
service/     GraphNodeService        all graph logic: level, parentChain, tree, aggregates, filters
repository/  GraphNodeRepository     loads the JSON once, holds the lookup maps
mapper/      NodeMapper              converts model objects to response objects
model/       GraphData, GraphNode,   read-only data, shaped like the JSON file
             NodeTransaction, TxnType
dto/         NodeDetailsResponse, ChildTreeNode, TransactionDto, LevelAggregate(s)Response,
             ChildrenTransactionsResponse, ApiError       shapes of the JSON responses
exception/   NodeNotFoundException, InvalidRequestException, CycleDetectedException,
             GlobalExceptionHandler  turns exceptions into JSON errors with the right status
config/      OpenApiConfig           title/description for Swagger UI
health/      GraphDataHealthIndicator  "graphData" entry in /actuator/health
```

## Validation

Input is checked at the edge, before any logic runs:

- **Single-parameter rules** use Bean Validation annotations on the controller: `@Min(1) @Max(5)` on `maxDepth`, `@PositiveOrZero` on the amounts. Spring validates them before calling the method; failures raise `HandlerMethodValidationException`, mapped to 400.
- **Rules involving several values** (`minAmount <= maxAmount`) or domain values (`txnType` must be a known type, case-insensitive) are checked in the service and raise `InvalidRequestException` (400).
- **Wrong types** (`maxDepth=abc`) are rejected by Spring's conversion (`MethodArgumentTypeMismatchException`, 400).

## Data types

- `amount` is `BigDecimal`: exact decimals, so totals and range filters never suffer floating-point error.
- `timestamp` is `Instant`: parsed and validated when the file is loaded, serialized back as ISO-8601 (`2025-01-01T10:00:00Z`).

## Testing

- **Service unit tests** (Mockito) use a small hand-made graph, including an orphan and deliberately broken graphs for cycles, so every rule is tested in isolation.
- **Repository tests** load the real data file.
- **Controller tests** (`@WebMvcTest`) check URLs, validation, JSON names and error mapping with the service mocked.
- **Integration tests** (`@SpringBootTest`) run the whole app on the real data, plus the Actuator and OpenAPI endpoints.

## Operations

- **Swagger UI** at `/swagger-ui.html` (springdoc), generated from the controller and its `@Operation`/`@Parameter` annotations.
- **Actuator** exposes `/actuator/health` and `/actuator/info`. A custom `GraphDataHealthIndicator` reports `DOWN` if no nodes are loaded, so a load balancer or Kubernetes probe would not route traffic to an instance with no data.

Dependencies only point one way: controller → service → repository / mapper → model.
The `dto` package does not depend on `model` at all: responses use their own classes (`NodeSummary`,
`TransactionDto`, `ChildTreeNode`), and `NodeMapper` is the only place that knows both sides. The internal
model can change without silently changing the JSON clients receive.

## Loading the data

`GraphNodeRepository` runs once at startup (`@PostConstruct`):

1. Reads `transactions-graph-nodes.json` from the classpath with Spring's `ObjectMapper` into `GraphData` (`{ "nodes": [...] }`).
2. Builds two maps:
   - `nodeById`: `Map<String, GraphNode>`, for O(1) lookup of any node.
   - `childrenByParentId`: `Map<String, List<GraphNode>>`, for O(1) lookup of a node's direct children.
3. Makes the children lists read-only. Model classes have getters only, and `GraphNode.getTransactions()` returns an unmodifiable view, so request handling can never change the stored data.

If the file is missing or unreadable, startup fails with a clear message rather than serving an empty graph.
Nodes without an id are skipped, and duplicate ids keep the first occurrence; both are logged.

The file is not assumed to be sorted. Neither the maps nor the logic depend on order; children are kept in file order only so responses are stable.

## Computing level and parentChain

A node's level and ancestors are not stored; they come from following `parentId` links upwards:

```
current = node
while current.parentId != null:
    parent = nodeById[current.parentId]
    if parent is missing: stop          // orphan: treat current as root
    if parent already visited: CYCLE   // see below
    add parent to chain
    current = parent
reverse chain                           // collected bottom-up, returned root-first
level = chain.size()
isRoot = chain is empty
```

One walk gives both `parentChain` and `level`, so they can never disagree. Cost is O(depth).

## Children, next-level transactions and the children tree

- **Direct children**: a single lookup in `childrenByParentId`. `isLeaf` is "that list is empty".
- **nextLevelTransactions**: the transactions of each direct child, keyed by child id (a `LinkedHashMap`, so it matches the `children` order).
- **childrenTree (`maxDepth` > 1)**: recursive depth-first walk from the node, stopping at `maxDepth`. `maxDepth` is capped at 5, so recursion depth is bounded. Cost is O(number of nodes in the tree).

## Per-level aggregates

A breadth-first walk processes the subtree one level at a time:

```
currentLevel = [node]
while currentLevel not empty:
    record totals for currentLevel
    currentLevel = all children of currentLevel
```

Each level's totals (`nodeCount`, `transactionCount`, `totalAmount`, `creditAmount`, `debitAmount`, `netAmount`) are summed as `BigDecimal`, so they are exact. Cost is O(nodes + transactions in the subtree).

## Orphans

A node whose `parentId` points to a node that does not exist is treated as a root: the upward walk stops at it, so it gets level 0, an empty `parentChain` and `isRoot = true`. Its own children work normally (they are found by `childrenByParentId`, which does not care whether the parent's parent exists). In the dataset, `N19` (parent `N99`) is such a node.

## Cycles

Every walk keeps a `visited` set of node ids:

- **Walking up** (`parentChain`): the starting node is put in the set first. If a parent is already in the set, the chain has looped, e.g. N2 → N4 → N2.
- **Walking down** (children tree, aggregates): every node reached is added to the set. In a valid tree each node has exactly one parent, so reaching the same node twice can only mean a cycle.

Either case throws `CycleDetectedException`, returned as `500 CYCLE_DETECTED` with the node ids involved. Without the visited set, a cycle would mean an infinite loop or a stack overflow.

Every request walks up first. A node that is itself in a cycle is therefore caught immediately, while nodes elsewhere in the graph keep working. This was verified by running against a copy of the data with N2 and N4 pointing at each other: `/N4`, `/N2` and `/N8` (below the loop) return `CYCLE_DETECTED`, while `/N1` still returns normally.

## Errors

Services only throw exceptions; `GlobalExceptionHandler` (`@RestControllerAdvice`) maps them to statuses and one JSON shape (`ApiError`):

| Exception | Status |
|-----------|--------|
| `NodeNotFoundException` | 404 |
| `InvalidRequestException`, `HandlerMethodValidationException`, `MethodArgumentTypeMismatchException` | 400 |
| `CycleDetectedException` | 500 |
| Spring's own HTTP errors (unknown URL, wrong method) | their own status |
| anything else | 500, details logged, generic message returned |

## Scaling and extending

- **Bigger dataset that still fits in memory**: the current design holds up. Lookups are O(1); a request costs O(depth) going up and O(subtree) going down. Because the data never changes after startup, results such as each node's level could be computed once at load time and cached, making every lookup O(1).
- **Cycle check at startup**: walking every node once at load time would find cycles before any request and could refuse to start or log them all at once.
- **Data in a database**: only `GraphNodeRepository` changes, for example to a JPA repository on a `nodes` table with an index on `parent_id`. Ancestors and subtrees can then be fetched in one query with a recursive CTE (`WITH RECURSIVE`) instead of one query per level.
- **Data that changes at runtime**: replace the plain maps with a reload-and-swap (build new maps, then replace the reference atomically), or move to the database option above.
- **Very large or very deep graphs**: replace the recursive tree walk with an iterative one, add paging to `children` and `transactions`, and consider a graph database for multi-hop queries.
- **Multiple currencies**: aggregate per currency (or convert to one) instead of summing amounts directly.
- **New filters or endpoints**: filters are composed as `Predicate<NodeTransaction>`, so adding one (date range, direction) is one extra `and(...)`.
