# Job Hunt Copilot

Checks how well a job posting fits my profile, and shows the evidence for every answer.

- **Parse:** Claude Haiku turns a posting (text or URL) into structured data.
- **Search:** my profile is searchable by meaning (RAG with local embeddings).
- **Judge:** Claude Sonnet compares each must-have with the profile text that was found. Java code then checks that every quote is really in that text.
- **Save:** postings and fit reports are stored in Postgres, so the same posting is parsed only once.

**Stack:** Java 25, Spring Boot 4.2, Spring AI 2.1, Claude (Anthropic API), Ollama (`nomic-embed-text`), PostgreSQL + pgvector, Flyway.

New to the AI terms? See the [AI glossary](docs/ai-glossary.md).

## Architecture

### System context (C4 level 1)
Who uses the app and which external systems it talks to.

```mermaid
flowchart LR
    me(["👤 <b>Job seeker</b><br/>pastes job posts,<br/>maintains profile files"])
    app["<b>Job Hunt Copilot</b><br/>Spring Boot app"]
    claude["<b>Anthropic API</b><br/>Claude Haiku + Sonnet<br/><i>external</i>"]
    sites["<b>Job sites</b><br/>career pages<br/><i>external</i>"]

    me -- "REST / JSON" --> app
    app -- "parse posting, judge fit<br/>(HTTPS)" --> claude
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
            pg[("<b>PostgreSQL + pgvector</b><br/>vector_store (HNSW · cosine)<br/>job_posting, fit_report<br/>:5434")]
        end
    end

    claude["<b>Anthropic API</b><br/>claude-haiku-5-5 (parse)<br/>claude-sonnet-5-5 (judge)"]
    sites["<b>Job sites</b>"]

    me -- "HTTP" --> app
    app -- "reads" --> files
    app -- "embed text" --> ollama
    app -- "chunks, postings, reports<br/>(JDBC / JPA)" --> pg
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
        fc["FitController<br/>POST /api/fit/check<br/>GET /api/fit/reports<br/>GET /api/fit/reports/{id}"]
        pc["ProfileController<br/>POST /api/profile/ingest<br/>GET /api/profile/search"]
    end

    subgraph svc["Services"]
        js["JobService<br/>find by hash or parse"]
        jf["JobPostFetcher<br/>jsoup"]
        fs["FitService<br/>runs the fit check"]
        hr["HardRuleService<br/>deal-breakers"]
        es["EvidenceService<br/>profile text per must-have"]
        fj["FitJudgeService<br/>prompt + structured output"]
        qs["QuoteService<br/>verifies quotes"]
        sc["FitScorerService<br/>score + gaps"]
        fr["FitReportService<br/>stores and reads jobs + reports"]
        ss["ProfileSearchService<br/>similarity search"]
        is["IngestService<br/>read → chunk → load"]
    end

    subgraph data["Data access"]
        jpa["JobPostingRepository<br/>FitReportRepository<br/>Spring Data JPA"]
        vs["VectorStore<br/>(Spring AI PgVectorStore)"]
        repo["ProfileChunkRepository<br/>JdbcClient SQL"]
    end

    cc["ChatClient<br/>(Spring AI)"]

    jc --> js
    fc --> fs
    fc --> fr
    pc --> is
    pc --> ss

    fs --> js
    fs --> hr
    fs --> es
    fs --> fj
    fs --> qs
    fs --> sc
    fs --> fr

    js --> jf
    js --> cc
    js --> fr
    fj --> cc
    es --> ss
    fr --> jpa
    ss --> vs
    is --> vs
    is --> repo

    cc -.-> claude["Anthropic API"]
    vs -.-> ollama["Ollama"]
    vs -.-> pg[("PostgreSQL + pgvector")]
    repo -.-> pg
    jpa -.-> pg
```

`VectorStore` handles embedding + insert + similarity search. `ProfileChunkRepository` holds the SQL the `VectorStore` API doesn't offer (existence check, precise deletes). Flyway creates `job_posting` and `fit_report`; Spring AI creates `vector_store`.

## Flows

### Parse a job posting: `POST /api/jobs/parse`

```mermaid
sequenceDiagram
    actor U as Job seeker
    participant C as JobController
    participant S as JobService
    participant F as JobPostFetcher
    participant DB as Postgres
    participant AI as Claude Haiku

    U->>C: { text } or { url }
    C->>C: validate (text ≤ 50k, valid URL, one of both)
    C->>S: parseJobPosting
    opt only url given
        S->>F: fetchText(url)
        F-->>S: page text (≤ 50k chars)
    end
    S->>S: SHA-256 of the normalized text
    S->>DB: find posting by hash
    alt known posting
        DB-->>S: stored result (no LLM call)
    else new posting
        S->>AI: system prompt (rules) + user prompt (posting)
        AI-->>S: JSON matching JobPostingResponse
        S->>DB: save posting + parsed result
    end
    S-->>U: JobPostingResponse
```

### Check the fit: `POST /api/fit/check`

```mermaid
sequenceDiagram
    actor U as Job seeker
    participant F as FitService
    participant J as JobService
    participant E as EvidenceService
    participant AI as Claude Sonnet
    participant DB as Postgres

    U->>F: { text } or { url }
    F->>J: findOrParse
    J-->>F: posting (stored or newly parsed)
    F->>F: check hard rules (German level)
    alt a rule fails
        F->>DB: save report
        F-->>U: DEAL_BREAKER + reasons
    else no rule fails
        F->>E: search profile, top 3 chunks per must-have
        E-->>F: evidence
        F->>AI: must-haves + evidence
        AI-->>F: MET / PARTIAL / MISSING + quote
        F->>F: verify quotes, calculate score + gaps
        F->>DB: save report + judge model
        F-->>U: ASSESSED + score, matches, gaps
    end
```

- **Rules before AI:** a deal-breaker stops the check before the judge is called, so it costs nothing extra.
- **Quotes are verified in Java:** if a quote isn't in the evidence, `MET` becomes `PARTIAL` and `PARTIAL` becomes `MISSING`.
- **The score is calculated in Java, not by the LLM:** the average of `MET` = 1, `PARTIAL` = 0.5 and `MISSING` = 0, as 0–100. It is `null` if the posting has no must-haves.
- **Every check saves a new report**, because the profile may have changed since the last one. Only the parsed posting is reused.

### Read saved reports

| Endpoint | Returns |
|---|---|
| `GET /api/fit/reports` | Short list, newest first: title, company, verdict, score |
| `GET /api/fit/reports/{id}` | Full report with matches, quotes and gaps; `404` if the id is unknown |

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

Needs Docker, a JDK 25 and an Anthropic API key. `bootRun` starts Postgres and Ollama from `compose.yaml`.

Put your profile in `./profile` (git-ignored): Markdown files with `##` headings, plus a `candidate.yaml` for the hard rules:

```yaml
copilot:
  candidate:
    german-level: B2
    accepted-work-models: [REMOTE, HYBRID]
    salary-floor: 60000
```

Only the German level is checked so far.

```bash
export ANTHROPIC_API_KEY=...
./gradlew bootRun
```

```bash
# 1. ingest the Markdown files in ./profile
curl -X POST localhost:8080/api/profile/ingest

# 2. check how well a job fits
curl -X POST localhost:8080/api/fit/check \
  -H 'Content-Type: application/json' \
  -d '{"text": "Senior Java Developer (m/w/d) ..."}'

# 3. read the saved reports
curl localhost:8080/api/fit/reports
curl localhost:8080/api/fit/reports/1

# only parse a posting, or only search the profile
curl -X POST localhost:8080/api/jobs/parse \
  -H 'Content-Type: application/json' \
  -d '{"url": "https://example.com/jobs/123"}'
curl 'localhost:8080/api/profile/search?q=kafka'
```

## Privacy

Embeddings are created locally with Ollama. The fit check sends the job's must-haves and the matching profile excerpts to the Anthropic API. The `profile/` folder is never committed.

## Build

```bash
./gradlew spotlessApply   # format (palantir-java-format)
./gradlew build           # Error Prone, formatting check, tests (Testcontainers, needs Docker)
```

CI runs `./gradlew build` on every pull request.
