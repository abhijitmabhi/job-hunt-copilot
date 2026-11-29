package com.ama.jobhuntcopilot.repository;

import java.util.Collection;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class ProfileChunkRepository {
    public static final String TYPE_PROFILE = "profile";

    private final JdbcClient jdbcClient;

    public ProfileChunkRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    public boolean existsVersion(String source, String hash) {
        return jdbcClient
                .sql("""
                        select exists (
                            select 1 from vector_store
                            where metadata->>'type' = :type
                              and metadata->>'source' = :source
                              and metadata->>'hash' = :hash
                        )
                        """)
                .param("type", TYPE_PROFILE)
                .param("source", source)
                .param("hash", hash)
                .query(Boolean.class)
                .single();
    }

    // "is distinct from", not "<>": NULL <> 'x' is NULL, so chunks without a hash would never be deleted
    public int deleteOtherVersions(String source, String hash) {
        return jdbcClient
                .sql("""
                        delete from vector_store
                        where metadata->>'type' = :type
                          and metadata->>'source' = :source
                          and metadata->>'hash' is distinct from :hash
                        """)
                .param("type", TYPE_PROFILE)
                .param("source", source)
                .param("hash", hash)
                .update();
    }

    public int deleteSourcesNotIn(Collection<String> sources) {
        return jdbcClient
                .sql("""
                        delete from vector_store
                        where metadata->>'type' = :type
                          and not (metadata->>'source' = any(:sources))
                        """)
                .param("type", TYPE_PROFILE)
                .param("sources", sources.toArray(String[]::new))
                .update();
    }
}
