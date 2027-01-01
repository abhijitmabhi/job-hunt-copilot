package com.ama.jobhuntcopilot.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.ama.jobhuntcopilot.exception.FitReportNotFoundException;
import com.ama.jobhuntcopilot.service.FitReportService;
import com.ama.jobhuntcopilot.service.FitService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

@WebMvcTest(FitController.class)
class FitControllerTest {
    @Autowired
    private MockMvcTester mvc;

    @MockitoBean
    private FitService fitService;

    @MockitoBean
    private FitReportService fitReportService;

    @Test
    void shouldReturn404WhenReportIsUnknown() {
        // given
        when(fitReportService.findReportById(99L))
                .thenThrow(new FitReportNotFoundException("Fit report not found for id: 99"));

        // when / then
        assertThat(mvc.get().uri("/api/fit/reports/99"))
                .hasStatus(HttpStatus.NOT_FOUND)
                .bodyJson()
                .extractingPath("$.detail")
                .isEqualTo("Fit report not found for id: 99");
    }
}
