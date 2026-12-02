package com.aurafit.advertisement.controller;

import com.aurafit.business.advertisement.controller.AdminAdvertisementController;
import com.aurafit.business.advertisement.dto.AdvertisementDto;
import com.aurafit.business.advertisement.dto.AdvertisementRequest;
import com.aurafit.business.advertisement.service.AdvertisementService;
import com.aurafit.business.user.repository.UserRepository;
import com.aurafit.common.exception.GlobalExceptionHandler;
import com.aurafit.config.SecurityConfig;
import com.aurafit.security.JwtAuthenticationFilter;
import com.aurafit.security.JwtTokenProvider;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * R-05: advertisement management is ADMIN-only, every /api/admin/** route rejects customers
 * (even one that forgets @PreAuthorize), and banner links cannot carry script or off-site tricks.
 */
@WebMvcTest(AdminAdvertisementController.class)
@ContextConfiguration(classes = {
        AdminAdvertisementController.class,
        AdminAdvertisementControllerSecurityTest.AdminProbeController.class,
        GlobalExceptionHandler.class,
        SecurityConfig.class,
        JwtAuthenticationFilter.class
})
class AdminAdvertisementControllerSecurityTest {

    private static final String ADS_URL = "/api/admin/advertisements";

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private AdvertisementService advertisementService;

    @MockBean
    private JwtTokenProvider jwtTokenProvider;

    @MockBean
    private UserDetailsService userDetailsService;

    @MockBean
    private UserRepository userRepository;

    @Test
    void anonymousUserCannotListAds() throws Exception {
        mockMvc.perform(get(ADS_URL))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(advertisementService);
    }

    @Test
    void customerCannotListAds() throws Exception {
        mockMvc.perform(get(ADS_URL).with(user("customer@aurafit.vn").roles("CUSTOMER")))
                .andExpect(status().isForbidden());

        verifyNoInteractions(advertisementService);
    }

    @Test
    void customerCannotCreateAds() throws Exception {
        mockMvc.perform(post(ADS_URL)
                        .with(user("customer@aurafit.vn").roles("CUSTOMER"))
                        .contentType(APPLICATION_JSON)
                        .content(adWithTarget("https://aurafit.vn/khuyen-mai")))
                .andExpect(status().isForbidden());

        verifyNoInteractions(advertisementService);
    }

    @Test
    void staffCannotDeleteAds() throws Exception {
        mockMvc.perform(delete(ADS_URL + "/1").with(user("staff@aurafit.vn").roles("STAFF")))
                .andExpect(status().isForbidden());

        verifyNoInteractions(advertisementService);
    }

    @Test
    void adminCanCreateAdWithHttpsTarget() throws Exception {
        when(advertisementService.createAd(any(AdvertisementRequest.class))).thenReturn(new AdvertisementDto());

        mockMvc.perform(post(ADS_URL)
                        .with(user("admin@aurafit.vn").roles("ADMIN"))
                        .contentType(APPLICATION_JSON)
                        .content(adWithTarget("https://aurafit.vn/khuyen-mai")))
                .andExpect(status().isOk());

        verify(advertisementService).createAd(any(AdvertisementRequest.class));
    }

    @Test
    void adminCanLinkToAnInternalPage() throws Exception {
        when(advertisementService.createAd(any(AdvertisementRequest.class))).thenReturn(new AdvertisementDto());

        mockMvc.perform(post(ADS_URL)
                        .with(user("admin@aurafit.vn").roles("ADMIN"))
                        .contentType(APPLICATION_JSON)
                        .content(adWithTarget("/events/le-hoi-tet")))
                .andExpect(status().isOk());
    }

    @Test
    void adminCannotSaveJavascriptLink() throws Exception {
        mockMvc.perform(post(ADS_URL)
                        .with(user("admin@aurafit.vn").roles("ADMIN"))
                        .contentType(APPLICATION_JSON)
                        .content(adWithTarget("javascript:alert(document.cookie)")))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(advertisementService);
    }

    @Test
    void adminCannotSaveProtocolRelativeLink() throws Exception {
        mockMvc.perform(post(ADS_URL)
                        .with(user("admin@aurafit.vn").roles("ADMIN"))
                        .contentType(APPLICATION_JSON)
                        .content(adWithTarget("//evil.example/phishing")))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(advertisementService);
    }

    @Test
    void adminCannotSaveBackslashRedirectTrick() throws Exception {
        // JSON "/\\evil.example" is the string /\evil.example, which browsers treat like //evil.example
        mockMvc.perform(post(ADS_URL)
                        .with(user("admin@aurafit.vn").roles("ADMIN"))
                        .contentType(APPLICATION_JSON)
                        .content(adWithTarget("/\\\\evil.example")))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(advertisementService);
    }

    @Test
    void anyAdminRouteRejectsCustomersEvenWithoutPreAuthorize() throws Exception {
        mockMvc.perform(get("/api/admin/__probe").with(user("customer@aurafit.vn").roles("CUSTOMER")))
                .andExpect(status().isForbidden());
    }

    @Test
    void staffStillReachesAdminRoutesThatAllowStaff() throws Exception {
        mockMvc.perform(get("/api/admin/__probe").with(user("staff@aurafit.vn").roles("STAFF")))
                .andExpect(status().isOk());
    }

    private static String adWithTarget(String targetUrl) {
        return """
                {"name": "Banner Tết", "imageUrl": "https://res.cloudinary.com/aurafit/banner.jpg",
                 "targetUrl": "%s", "position": "LEFT"}
                """.formatted(targetUrl);
    }

    /** Stand-in for a future /api/admin endpoint whose author forgot @PreAuthorize. */
    @RestController
    static class AdminProbeController {
        @GetMapping("/api/admin/__probe")
        String probe() {
            return "ok";
        }
    }
}
