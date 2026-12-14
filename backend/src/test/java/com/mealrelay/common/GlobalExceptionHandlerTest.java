package com.mealrelay.common;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.mealrelay.common.exception.AccountNotVerifiedException;
import com.mealrelay.common.exception.GlobalExceptionHandler;
import com.mealrelay.common.exception.InsufficientQuantityException;
import com.mealrelay.common.exception.ResourceNotFoundException;
import java.util.function.Supplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@ExtendWith(MockitoExtension.class)
class GlobalExceptionHandlerTest {

    @Mock
    private Supplier<String> actionSupplier;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new TestDummyController(actionSupplier))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void shouldMapInsufficientQuantityToConflict() throws Exception {
        when(actionSupplier.get()).thenThrow(new InsufficientQuantityException("Only 5 servings remain"));

        mockMvc.perform(get("/test/trigger"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.errorCode").value("INSUFFICIENT_QUANTITY"))
                .andExpect(jsonPath("$.message").value("Only 5 servings remain"));
    }

    @Test
    void shouldMapAccountNotVerifiedToForbidden() throws Exception {
        when(actionSupplier.get()).thenThrow(new AccountNotVerifiedException("Organization pending approval"));

        mockMvc.perform(get("/test/trigger"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("ACCOUNT_NOT_VERIFIED"));
    }

    @Test
    void shouldMapResourceNotFoundTo404() throws Exception {
        when(actionSupplier.get()).thenThrow(new ResourceNotFoundException("Donation not found"));

        mockMvc.perform(get("/test/trigger"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("RESOURCE_NOT_FOUND"));
    }

    @Test
    void shouldHideInternalDetailsOnUnexpectedException() throws Exception {
        when(actionSupplier.get()).thenThrow(new IllegalStateException("Sensitive DB detail"));

        mockMvc.perform(get("/test/trigger"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.errorCode").value("INTERNAL_SERVER_ERROR"))
                .andExpect(jsonPath("$.message").value("An unexpected error occurred"));
    }

    @RestController
    static class TestDummyController {
        private final Supplier<String> supplier;

        TestDummyController(Supplier<String> supplier) {
            this.supplier = supplier;
        }

        @GetMapping("/test/trigger")
        String trigger() {
            return supplier.get();
        }
    }
}
