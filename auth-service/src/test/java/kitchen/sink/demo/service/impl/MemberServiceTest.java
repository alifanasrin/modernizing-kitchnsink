package kitchen.sink.demo.service.impl;

import feign.FeignException;
import feign.Request;
import kitchen.sink.demo.client.MemberServiceClient;
import kitchen.sink.demo.exception.MemberServiceException;
import kitchen.sink.demo.dto.request.CreateMemberRequest;
import kitchen.sink.demo.dto.request.RegistrationRequest;
import kitchen.sink.demo.dto.response.RegistrationResponse;
import kitchen.sink.demo.entity.Member;
import kitchen.sink.demo.repository.MemberRepository;
import kitchen.sink.demo.security.PasswordPolicy;
import kitchen.sink.demo.exception.ForbiddenException;
import kitchen.sink.demo.exception.NotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.dao.DuplicateKeyException;

import org.springframework.http.HttpStatus;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Map;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MemberServiceTest {

    @Mock
    kitchen.sink.demo.service.DefaultRoleAssigner defaultRoleAssigner;

    @Mock
    MemberRepository memberRepository;

    @Mock
    PasswordEncoder passwordEncoder;

    @Mock
    PasswordPolicy passwordPolicy;

    @Mock
    MemberServiceClient memberServiceClient;

    @Mock
    kitchen.sink.demo.repository.SessionRepository sessionRepository;

    MemberService service;

    static final Instant NOW = Instant.parse("2026-11-03T10:00:00Z");

    @BeforeEach
    void setUp() {
        service = new MemberService(memberRepository, passwordEncoder, passwordPolicy, memberServiceClient,
                defaultRoleAssigner, sessionRepository, java.time.Clock.fixed(NOW, java.time.ZoneOffset.UTC));
    }

    private static RegistrationRequest validRequest() {
        return new RegistrationRequest("Ann", "Lee", "ann@example.com", "1234567890", "s3cretPass");
    }

    @Test
    @Tag("critical")
    void shouldSaveMemberWithRequestFields_whenRequestIsValid() {
        service.registerUser(validRequest());

        ArgumentCaptor<Member> saved = ArgumentCaptor.forClass(Member.class);
        verify(memberRepository).save(saved.capture());
        assertThat(saved.getValue().getFirstName()).isEqualTo("Ann");
        assertThat(saved.getValue().getLastName()).isEqualTo("Lee");
        assertThat(saved.getValue().getEmail()).isEqualTo("ann@example.com");
        assertThat(saved.getValue().getPhoneNo()).isEqualTo("1234567890");
    }

    @Test
    @Tag("critical")
    void shouldGiveTheNewMemberTheDefaultRole_afterMemberServiceAcceptedIt() {
        when(memberRepository.save(any(Member.class))).thenAnswer(inv -> {
            Member m = inv.getArgument(0);
            org.springframework.test.util.ReflectionTestUtils.setField(m, "id", "m1");
            return m;
        });

        service.registerUser(validRequest());

        org.mockito.InOrder order = org.mockito.Mockito.inOrder(memberServiceClient, defaultRoleAssigner);
        order.verify(memberServiceClient).createMember(any());
        order.verify(defaultRoleAssigner).assignTo("m1");
    }

    @Test
    @Tag("critical")
    void shouldStoreHashedPassword_neverTheRawOne() {
        when(passwordEncoder.encode("s3cretPass")).thenReturn("$2a$hashed");

        service.registerUser(validRequest());

        ArgumentCaptor<Member> saved = ArgumentCaptor.forClass(Member.class);
        verify(memberRepository).save(saved.capture());
        assertThat(saved.getValue().getPasswordHash()).isEqualTo("$2a$hashed");
    }

    @Test
    @Tag("critical")
    void shouldNotRetry_whenEmailIsDuplicate() {
        when(memberRepository.save(any(Member.class)))
                .thenThrow(new DuplicateKeyException("E11000 index: uk_member_email dup key"));
        RegistrationRequest request = validRequest();

        assertThatThrownBy(() -> service.registerUser(request)).isInstanceOf(DuplicateKeyException.class);
        verify(memberRepository, times(1)).save(any(Member.class));
        verify(memberServiceClient, never()).createMember(any());
    }

    @Test
    @Tag("critical")
    void shouldCreateMemberInMemberService_withoutAnyPassword() {
        service.registerUser(validRequest());

        verify(memberServiceClient).createMember(
                new CreateMemberRequest("ann@example.com", "1234567890", "Ann", "Lee"));
    }

    private static FeignException feignError(int status) {
        var request = Request.create(Request.HttpMethod.POST, "http://member-service/members", Map.of(),
                new byte[0], StandardCharsets.UTF_8, null);
        return FeignException.errorStatus("createMember",
                feign.Response.builder().status(status).request(request).headers(Map.of()).build());
    }

    @Test
    @Tag("critical")
    void shouldUndoRegistrationAnd503_whenMemberServiceIsUnavailable() {
        doThrow(feignError(503)).when(memberServiceClient).createMember(any());

        assertThatThrownBy(() -> service.registerUser(validRequest()))
                .isInstanceOfSatisfying(MemberServiceException.class,
                        e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
        verify(memberRepository).delete(any(Member.class));
    }

    @Test
    @Tag("critical")
    void shouldUndoRegistrationAnd500_whenMemberServiceFails() {
        doThrow(feignError(500)).when(memberServiceClient).createMember(any());

        assertThatThrownBy(() -> service.registerUser(validRequest()))
                .isInstanceOfSatisfying(MemberServiceException.class,
                        e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR));
        verify(memberRepository).delete(any(Member.class));
    }

    @Test
    void shouldAnswer409_whenMemberServiceAlreadyHasTheEmail() {
        doThrow(feignError(409)).when(memberServiceClient).createMember(any());

        assertThatThrownBy(() -> service.registerUser(validRequest()))
                .isInstanceOfSatisfying(MemberServiceException.class,
                        e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.CONFLICT));
        verify(memberRepository).delete(any(Member.class));
    }

    @Test
    void shouldSaveLowerCasedTrimmedEmail_whenEmailHasMixedCase() {
        service.registerUser(new RegistrationRequest("Ann", "Lee", "  Ann@Example.COM ", "1234567890", "s3cretPass"));

        ArgumentCaptor<Member> saved = ArgumentCaptor.forClass(Member.class);
        verify(memberRepository).save(saved.capture());
        assertThat(saved.getValue().getEmail()).isEqualTo("ann@example.com");
    }

    @Test
    void shouldReturnSuccessMessage_whenRequestIsValid() {
        RegistrationResponse response = service.registerUser(validRequest());

        assertThat(response.message()).isEqualTo("User Registered");
    }

    @Test
    @Tag("critical")
    void shouldPropagateDuplicateKeyException_whenEmailAlreadyExists() {
        when(memberRepository.save(any(Member.class))).thenThrow(new DuplicateKeyException("duplicate"));
        RegistrationRequest request = validRequest();

        assertThatThrownBy(() -> service.registerUser(request))
                .isInstanceOf(DuplicateKeyException.class);
    }

    @Test
    @Tag("critical")
    void shouldSaveTheMemberWithTheEncodedPasswordOnly() {
        service.registerUser(validRequest());

        ArgumentCaptor<Member> saved = ArgumentCaptor.forClass(Member.class);
        verify(memberRepository).save(saved.capture());
        assertThat(saved.getValue().getPasswordHash()).isNotEqualTo(validRequest().password());
    }

    private static Member deactivationTarget() {
        Member m = new Member("ann@example.com", "1234567890", "Ann", "Lee", "$2a$h");
        org.springframework.test.util.ReflectionTestUtils.setField(m, "id", "m1");
        return m;
    }

    @Test
    @Tag("critical")
    void selfScope_deactivatesTheCallersOwnAccount_andDeletesTheirSessions() {
        when(memberRepository.deactivate("ann@example.com", NOW)).thenReturn(deactivationTarget());

        service.deactivate(" Ann@Example.com ", "ann@example.com", false);

        verify(sessionRepository).deleteByUserId("m1");
    }

    @Test
    @Tag("critical")
    void selfScope_refusesAnotherAccount_with403_andTouchesNothing() {
        assertThatThrownBy(() -> service.deactivate("bob@example.com", "ann@example.com", false))
                .isInstanceOf(ForbiddenException.class);

        verifyNoInteractions(memberRepository, sessionRepository);
    }

    @Test
    @Tag("critical")
    void anyScope_deactivatesSomeoneElse_withoutMatchingTheCaller() {
        Member bob = new Member("bob@example.com", "1234567890", "Bob", "Lee", "$2a$h");
        org.springframework.test.util.ReflectionTestUtils.setField(bob, "id", "m2");
        when(memberRepository.deactivate("bob@example.com", NOW)).thenReturn(bob);

        service.deactivate("bob@example.com", "ann@example.com", true);

        verify(sessionRepository).deleteByUserId("m2");
    }

    @Test
    void anyScope_returns404_whenThereIsNoSuchMember() {
        when(memberRepository.deactivate("nobody@example.com", NOW)).thenReturn(null);

        assertThatThrownBy(() -> service.deactivate("nobody@example.com", "ann@example.com", true))
                .isInstanceOf(NotFoundException.class).hasMessage("Member not found");

        verifyNoInteractions(sessionRepository);
    }

    @Test
    void deactivate_runsInOneTransaction() throws Exception {
        org.assertj.core.api.Assertions.assertThat(MemberService.class
                .getMethod("deactivate", String.class, String.class, boolean.class)
                .isAnnotationPresent(org.springframework.transaction.annotation.Transactional.class)).isTrue();
    }
}
