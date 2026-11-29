# Job Hunt Copilot

Turns a job posting into structured data with Claude and makes my profile searchable by meaning (RAG).
This is the base for the next step: checking how well a job fits my profile.

**Stack:** Java 25, Spring Boot 4.2, Spring AI 2.1, Claude (Anthropic API), Ollama (`nomic-embed-text`), PostgreSQL + pgvector.

## Architecture

### System context (C4 level 1)
Who uses the app and which external systems it talks to.

```mermaid
flowchart LR
    me(["👤 <b>Job seeker</b><br/>pastes job posts,<br/>maintains profile files"])
    app["<b>Job Hunt Copilot</b><br/>Spring Boot app"]
    claude["<b>Anthropic API</b><br/>Claude Haiku<br/><i>external</i>"]
    sites["<b>Job sites</b><br/>career pages<br/><i>external</i>"]

    me -- "REST / JSON" --> app
    app -- "parse posting<br/>(HTTPS)" --> claude
    app -- "fetch posting by URL<br/>(HTTPS)" --> sites

    classDef person fill:#08427b,color:#fff,stroke:#052e56
    classDef system fill:#1168bd,color:#fff,stroke:#0b4884
    classDef external fill:#999,color:#fff,stroke:#6b6b6b
    class me person
    class app system
    class claude,sites external
```

### Containers (C4 level 2)
What runs where. Postgres and Ollama run locally in Docker (`compose.yaml`).

```mermaid
flowchart LR
    me(["👤 Job seeker"])

    subgraph local["Local machine"]
        app["<b>Spring Boot app</b><br/>Java 25 · Spring AI<br/>REST API on :8080"]
        files[("<b>profile/*.md</b><br/>CV, projects,<br/>stories, preferences")]
        subgraph docker["Docker Compose"]
            ollama["<b>Ollama</b><br/>nomic-embed-text:v1.5<br/>text → 768-dim vector<br/>:11434"]
            pg[("<b>PostgreSQL + pgvector</b><br/>vector_store table<br/>HNSW · cosine<br/>:5434")]
        end
    end

    claude["<b>Anthropic API</b><br/>claude-haiku-5-5"]
    sites["<b>Job sites</b>"]

    me -- "HTTP" --> app
    app -- "reads" --> files
    app -- "embed text" --> ollama
    app -- "store / search chunks<br/>(JDBC)" --> pg
    app -- "chat + structured output" --> claude
    app -- "jsoup GET" --> sites

    classDef person fill:#08427b,color:#fff,stroke:#052e56
    classDef container fill:#438dd5,color:#fff,stroke:#2e6295
    classDef db fill:#438dd5,color:#fff,stroke:#2e6295
    classDef external fill:#999,color:#fff,stroke:#6b6b6b
    class me person
    class app,ollama container
    class pg,files db
    class claude,sites external
```

### Components inside the app (C4 level 3)

```mermaid
flowchart TB
    subgraph web["Controllers"]
        jc["JobController<br/>POST /api/jobs/parse"]
        pc["ProfileController<br/>POST /api/profile/ingest<br/>GET /api/profile/search"]
    end

    subgraph svc["Services"]
        js["JobService<br/>prompt + structured output"]
        jf["JobPostFetcher<br/>jsoup"]
        is["IngestService<br/>read → chunk → load"]
        ss["ProfileSearchService<br/>similarity search"]
    end

    subgraph data["Data access"]
        vs["VectorStore<br/>(Spring AI PgVectorStore)"]
        repo["ProfileChunkRepository<br/>JdbcClient SQL"]
    end

    cc["ChatClient<br/>(Spring AI)"]

    jc --> js
    js --> jf
    js --> cc
    pc --> is
    pc --> ss
    is --> vs
    is --> repo
    ss --> vs

    cc -.-> claude["Anthropic API"]
    vs -.-> ollama["Ollama"]
    vs -.-> pg[("pgvector")]
    repo -.-> pg
```

`VectorStore` handles embedding + insert + similarity search. `ProfileChunkRepository` holds the SQL the `VectorStore` API doesn't offer (existence check, precise deletes).

## Flows

### Parse a job posting: `POST /api/jobs/parse`

```mermaid
sequenceDiagram
    actor U as Job seeker
    participant C as JobController
    participant S as JobService
    participant F as JobPostFetcher
    participant AI as Claude (Anthropic API)

    U->>C: { text } or { url }
    C->>C: validate (text ≤ 50k, valid URL, one of both)
    C->>S: parseJobPosting
    opt only url given
        S->>F: fetchText(url)
        F-->>S: page text (≤ 50k chars)
    end
    S->>AI: system prompt (rules) + user prompt (posting)
    AI-->>S: JSON matching JobPosting
    S->>S: log token usage
    S-->>U: JobPosting
```

### Ingest the profile: `POST /api/profile/ingest`
Safe to run any number of times. Per Markdown file:

```mermaid
sequenceDiagram
    actor U as Job seeker
    participant I as IngestService
    participant R as ProfileChunkRepository
    participant V as VectorStore
    participant O as Ollama
    participant DB as pgvector

    U->>I: ingest
    loop each profile/*.md
        I->>I: SHA-256 of the file
        I->>R: existsVersion(source, hash)?
        R->>DB: select exists(...)
        alt unchanged
            R-->>I: true → skip (no embedding)
        else new or changed
            I->>I: read (one doc per ## heading),<br/>add title to text, split (~400 tokens)
            I->>V: add(chunks)
            V->>O: embed each chunk
            O-->>V: 768-dim vectors
            V->>DB: insert content, metadata, embedding
            I->>R: deleteOtherVersions(source, hash)
            Note over I,DB: add first, delete second:<br/>if Ollama fails, the old version stays
        end
    end
    I->>R: deleteSourcesNotIn(current files)
    I-->>U: { files, skipped, chunks }
```

### Search the profile: `GET /api/profile/search?q=…`

```mermaid
sequenceDiagram
    actor U as Job seeker
    participant S as ProfileSearchService
    participant V as VectorStore
    participant O as Ollama
    participant DB as pgvector

    U->>S: q, topK (default 5), minScore (default 0.55)
    S->>V: similaritySearch(q, topK, minScore, type == 'profile')
    V->>O: embed q
    O-->>V: query vector
    V->>DB: order by cosine distance, limit topK
    DB-->>V: closest chunks + scores
    V-->>S: Documents (score ≥ minScore)
    S-->>U: [ { title, source, score, text } ]
```

The default `minScore` of 0.55 was measured: irrelevant queries scored up to 0.543, most real matches 0.57–0.70.

## Run it

Needs Docker and a JDK 25. `bootRun` starts Postgres and Ollama from `compose.yaml`.

```bash
export ANTHROPIC_API_KEY=...
./gradlew bootRun
```

```bash
# parse a job posting
curl -X POST localhost:8080/api/jobs/parse \
  -H 'Content-Type: application/json' \
  -d '{"text": "Senior Java Developer (m/w/d) ..."}'

# ingest the Markdown files in ./profile (git-ignored)
curl -X POST localhost:8080/api/profile/ingest

# search the profile
curl 'localhost:8080/api/profile/search?q=kafka'
```

## Build

```bash
./gradlew spotlessApply   # format (palantir-java-format)
./gradlew build           # Error Prone, formatting check, tests (Testcontainers, needs Docker)
```

CI runs `./gradlew build` on every pull request.
