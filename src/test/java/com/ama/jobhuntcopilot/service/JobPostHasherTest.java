package com.ama.jobhuntcopilot.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class JobPostHasherTest {

    @Test
    void shouldReturnSha256HexThatFitsContentHashColumn() {
        // printf %s "Java Developer" | shasum -a 256
        assertThat(JobPostHasher.hash("Java Developer"))
                .isEqualTo("d1a2e1c095e7446b84d8cecf981d4367d86af354c9d6cf74b7c08a2189f3f27a")
                .hasSize(64);
    }

    @Test
    void shouldReturnSameHashForSameText() {
        assertThat(JobPostHasher.hash("Java Developer at Acme"))
                .isEqualTo(JobPostHasher.hash("Java Developer at Acme"));
    }

    @Test
    void shouldIgnoreWhitespaceDifferences() {
        String pasted = "  Java Developer\n\nat   Acme\t(Berlin)  ";
        String fetched = "Java Developer at Acme (Berlin)";

        assertThat(JobPostHasher.hash(pasted)).isEqualTo(JobPostHasher.hash(fetched));
    }

    @Test
    void shouldTreatComposedAndDecomposedCharactersAsEqual() {
        String composed = "Caf\u00e9 GmbH"; // é as one character (U+00E9)
        String decomposed = "Cafe\u0301 GmbH"; // e + combining accent (U+0301)
        // keep the escapes: both look identical in an editor, but must stay different strings
        assertThat(composed).isNotEqualTo(decomposed);

        assertThat(JobPostHasher.hash(composed)).isEqualTo(JobPostHasher.hash(decomposed));
    }

    @Test
    void shouldReturnDifferentHashForDifferentText() {
        assertThat(JobPostHasher.hash("Java Developer")).isNotEqualTo(JobPostHasher.hash("Java Developers"));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "\n\t"})
    void shouldRejectBlankText(String text) {
        assertThatThrownBy(() -> JobPostHasher.hash(text)).isInstanceOf(IllegalArgumentException.class);
    }
}
