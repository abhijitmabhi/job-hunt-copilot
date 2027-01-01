create table job_posting (
    id           bigint generated always as identity primary key,
    content_hash varchar(64) not null unique,
    source_url   text,
    source_text  text        not null,
    title        text,
    company      text,
    parsed       jsonb       not null,
    created_at   timestamptz not null default now()
);

create table fit_report (
    id                  bigint generated always as identity primary key,
    job_posting_id      bigint      not null references job_posting (id),
    verdict             varchar(20) not null,
    score               double precision,
    requirement_matches jsonb       not null,
    gaps                jsonb       not null,
    hard_rules          jsonb       not null,
    dealbreakers        jsonb       not null,
    judge_model         varchar(100),
    created_at          timestamptz not null default now()
);

create index idx_fit_report_job_posting on fit_report (job_posting_id);
