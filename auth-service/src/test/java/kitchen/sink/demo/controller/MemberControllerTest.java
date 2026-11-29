package kitchen.sink.demo.controller;

import kitchen.sink.demo.dto.request.RegistrationRequest;
import kitchen.sink.demo.dto.response.RegistrationResponse;
import kitchen.sink.demo.exception.GlobalExceptionHandler;
import org.springframework.http.HttpStatus;
import kitchen.sink.demo.service.MemberService;
import kitchen.sink.demo.exception.ForbiddenException;
import kitchen.sink.demo.exception.NotFoundException;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(MemberController.class)
@AutoConfigureMockMvc(addFilters = false) // security rules are covered in SecurityConfigTest
@ContextConfiguration(classes = {MemberController.class, GlobalExceptionHandler.class})
class MemberControllerTest {

    private static final String VALID_BODY =
            "{\"firstName\":\"Ann\",\"lastName\":\"Lee\",\"email\":\"ann@example.com\",\"phoneNo\":\"1234567890\",\"password\":\"s3cretPassphrase15\"}";

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    MemberService registrationService;

    @Test
    @Tag("critical")
    void shouldReturn200WithMessage_whenRequestIsValid() throws Exception {
        when(registrationService.registerUser(any(RegistrationRequest.class)))
                .thenReturn(new RegistrationResponse("Registered"));

        mockMvc.perform(post("/member/register").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Registered"));

        verify(registrationService).registerUser(
                new RegistrationRequest("Ann", "Lee", "ann@example.com", "1234567890", "s3cretPassphrase15"));
    }

    @Test
    @Tag("critical")
    void shouldReturn409_whenEmailAlreadyExists() throws Exception {
        when(registrationService.registerUser(any(RegistrationRequest.class)))
                .thenThrow(new DuplicateKeyException("duplicate"));

        mockMvc.perform(post("/member/register").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value("Member Already Exist"));
    }

    private static feign.FeignException feignError(int status) {
        var request = feign.Request.create(feign.Request.HttpMethod.POST, "http://member-service/members",
                java.util.Map.of(), new byte[0], java.nio.charset.StandardCharsets.UTF_8, null);
        return feign.FeignException.errorStatus("createMember",
                feign.Response.builder().status(status).request(request).headers(java.util.Map.of()).build());
    }

    @Test
    @Tag("critical")
    void shouldReturn409_whenMemberServiceAlreadyHasTheEmail() throws Exception {
        when(registrationService.registerUser(any(RegistrationRequest.class))).thenThrow(feignError(409));

        mockMvc.perform(post("/member/register").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Member Already Exist"));
    }

    @Test
    @Tag("critical")
    void shouldReturn503InTheUsualErrorBody_whenMemberServiceIsUnavailable() throws Exception {
        when(registrationService.registerUser(any(RegistrationRequest.class))).thenThrow(feignError(503));

        mockMvc.perform(post("/member/register").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value(503))
                .andExpect(jsonPath("$.message").value("Registration is temporarily unavailable, please try again later"));
    }

    @Test
    void shouldReturn500InTheUsualErrorBody_whenMemberServiceFails() throws Exception {
        when(registrationService.registerUser(any(RegistrationRequest.class))).thenThrow(feignError(500));

        mockMvc.perform(post("/member/register").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.message").value("Something went wrong, please try again later"));
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', textBlock = """
            blank name              | '' | Lee | ann@example.com | 1234567890 | s3cretPass
            name with digits        | Ann1 | Lee | ann@example.com | 1234567890 | s3cretPass
            name over 25 chars      | abcdefghijklmnopqrstuvwxyz | Lee | ann@example.com | 1234567890 | s3cretPass
            blank last name         | Ann | '' | ann@example.com | 1234567890 | s3cretPass
            last name with digits   | Ann | Lee2 | ann@example.com | 1234567890 | s3cretPass
            last name over 25 chars | Ann | abcdefghijklmnopqrstuvwxyz | ann@example.com | 1234567890 | s3cretPass
            blank email             | Ann | Lee | '' | 1234567890 | s3cretPass
            malformed email         | Ann | Lee | not-an-email | 1234567890 | s3cretPass
            blank phone             | Ann | Lee | ann@example.com | '' | s3cretPass
            phone under 10 digits   | Ann | Lee | ann@example.com | 123456789 | s3cretPass
            phone over 12 digits    | Ann | Lee | ann@example.com | 1234567890123 | s3cretPass
            phone with non-digits   | Ann | Lee | ann@example.com | 12345abcde | s3cretPass
            blank password          | Ann | Lee | ann@example.com | 1234567890 | ''
            password under 15 chars | Ann | Lee | ann@example.com | 1234567890 | short
            password over 64 chars | Ann | Lee | ann@example.com | 1234567890 | aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa
            """)
    @Tag("critical")
    void shouldReturn400AndSkipService_whenFieldIsInvalid(String scenario, String name, String lastName, String email, String phoneNo,
            String password)
            throws Exception {
        String body = "{\"firstName\":\"" + name + "\",\"lastName\":\"" + lastName + "\",\"email\":\"" + email + "\",\"phoneNo\":\"" + phoneNo
                + "\",\"password\":\"" + password + "\"}";

        mockMvc.perform(post("/member/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        verify(registrationService, never()).registerUser(any());
    }

    @Test
    void shouldReturn400_whenBodyIsMissing() throws Exception {
        mockMvc.perform(post("/member/register").contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest());

        verify(registrationService, never()).registerUser(any());
    }

    private static TestingAuthenticationToken caller(String... authorities) {
        return new TestingAuthenticationToken("ann@example.com", "n/a", authorities);
    }

    @Test
    @Tag("critical")
    void deactivate_passesTheSubjectAndAnyScope_whenTheTokenHasAccountDeactivateAny() throws Exception {
        mockMvc.perform(post("/member/deactivate/{email}", "bob@example.com")
                        .principal(caller("account:deactivate:any", "account:deactivate:self")))
                .andExpect(status().isNoContent());

        verify(registrationService).deactivate("bob@example.com", "ann@example.com", true);
    }

    @Test
    @Tag("critical")
    void deactivate_passesSelfScope_whenTheTokenOnlyHasAccountDeactivateSelf() throws Exception {
        mockMvc.perform(post("/member/deactivate/{email}", "ann@example.com")
                        .principal(caller("account:deactivate:self")))
                .andExpect(status().isNoContent());

        verify(registrationService).deactivate("ann@example.com", "ann@example.com", false);
    }

    @Test
    @Tag("critical")
    void deactivate_returns403_whenTheServiceRefusesAnotherAccount() throws Exception {
        doThrow(new ForbiddenException("You can only deactivate your own account"))
                .when(registrationService).deactivate("bob@example.com", "ann@example.com", false);

        mockMvc.perform(post("/member/deactivate/{email}", "bob@example.com").principal(caller("account:deactivate:self")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("You can only deactivate your own account"));
    }

    @Test
    void deactivate_returns404_whenThereIsNoSuchMember() throws Exception {
        doThrow(new NotFoundException("Member not found"))
                .when(registrationService).deactivate("nobody@example.com", "ann@example.com", true);

        mockMvc.perform(post("/member/deactivate/{email}", "nobody@example.com").principal(caller("account:deactivate:any")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Member not found"));
    }
}
