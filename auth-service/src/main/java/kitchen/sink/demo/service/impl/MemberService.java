package kitchen.sink.demo.service.impl;

import kitchen.sink.demo.service.DefaultRoleAssigner;
import kitchen.sink.demo.client.MemberServiceClient;
import kitchen.sink.demo.dto.request.CreateMemberRequest;
import kitchen.sink.demo.dto.request.RegistrationRequest;
import kitchen.sink.demo.dto.response.RegistrationResponse;
import feign.FeignException;
import kitchen.sink.demo.entity.Member;
import kitchen.sink.demo.exception.ForbiddenException;
import kitchen.sink.demo.exception.MemberServiceException;
import kitchen.sink.demo.exception.NotFoundException;
import kitchen.sink.demo.repository.MemberRepository;
import kitchen.sink.demo.repository.SessionRepository;
import kitchen.sink.demo.security.PasswordPolicy;
import kitchen.sink.demo.util.EmailNormalizer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

/**
 * Member lifecycle: registration and deactivation. One plain class (no interface), each method in its own
 * transaction.
 */
@Service
public class MemberService {
    private final MemberRepository memberRepository;
    private final PasswordEncoder passwordEncoder;
    private final PasswordPolicy passwordPolicy;
    private final MemberServiceClient memberServiceClient;
    private final DefaultRoleAssigner defaultRoleAssigner;
    private final SessionRepository sessionRepository;
    private final Clock clock;
    private static final Logger log = LoggerFactory.getLogger(MemberService.class);

    public MemberService(MemberRepository memberRepository, PasswordEncoder passwordEncoder,
                         PasswordPolicy passwordPolicy, MemberServiceClient memberServiceClient,
                         DefaultRoleAssigner defaultRoleAssigner, SessionRepository sessionRepository, Clock clock) {
        this.memberRepository = memberRepository;
        this.passwordEncoder = passwordEncoder;
        this.passwordPolicy = passwordPolicy;
        this.memberServiceClient = memberServiceClient;
        this.defaultRoleAssigner = defaultRoleAssigner;
        this.sessionRepository = sessionRepository;
        this.clock = clock;
    }

    /** Validates the password, saves the member and creates it in member-service (undone if that fails). */
    @Transactional
    public RegistrationResponse registerUser(RegistrationRequest request) {
        log.debug("registering a new member");
        String email = EmailNormalizer.normalize(request.email());
        passwordPolicy.validate(request.password());
        String passwordHash = passwordEncoder.encode(request.password());
        Member member = new Member(email, request.phoneNo(), request.firstName(), request.lastName(), passwordHash);
        // a duplicate email surfaces as DuplicateKeyException (unique index), which becomes the 409
        memberRepository.save(member);
        createInMemberService(member);
        defaultRoleAssigner.assignTo(member.getId());
        log.info("member {} registered", member.getId());
        return new RegistrationResponse("User Registered");
    }

    /**
     * Creates the member in member-service. If that fails the registration is undone: the saved member is deleted
     * (a MongoDB transaction would also roll back, but a standalone local MongoDB has none) and a
     * {@link MemberServiceException} carries the status to answer with. A 409 (member-service already has this
     * email) is answered like a duplicate registration.
     */
    private void createInMemberService(Member member) {
        try {
            memberServiceClient.createMember(new CreateMemberRequest(member.getEmail(), member.getPhoneNo(),
                    member.getFirstName(), member.getLastName()));
            log.info("member {} created in member-service", member.getId());
        } catch (FeignException e) {
            undoRegistration(member);
            // status -1 = no answer at all (connection refused, timeout)
            HttpStatus status = e.status() == 409 ? HttpStatus.CONFLICT
                    : (e.status() == 503 || e.status() == -1) ? HttpStatus.SERVICE_UNAVAILABLE
                    : HttpStatus.INTERNAL_SERVER_ERROR;
            log.error("member {} was not created in member-service (status {})", member.getId(), e.status());
            throw new MemberServiceException(status, switch (status) {
                case CONFLICT -> "Member Already Exist";
                case SERVICE_UNAVAILABLE -> "Registration is temporarily unavailable, please try again later";
                default -> "Something went wrong, please try again later";
            }, e);
        }
    }

    private void undoRegistration(Member member) {
        try {
            memberRepository.delete(member);
        } catch (RuntimeException e) {
            log.error("member {} could not be deleted after the member-service call failed", member.getId(), e);
        }
    }

    /**
     * Deactivates the account with this email. A deactivated member cannot log in, exchange an authorization code or
     * refresh a token, and their sessions are deleted (access tokens already issued stay valid until they expire). A caller whose permission has scope {@code self} ({@code anyScope}
     * false) may only deactivate their own account: the email must equal their token's {@code sub}, otherwise 403
     * (checked before the member is looked up, so it does not reveal whether another account exists). With scope
     * {@code any} no such match is needed. 404 if there is no such member; repeating the call changes nothing.
     */
    @Transactional
    public void deactivate(String email, String callerEmail, boolean anyScope) {
        String target = EmailNormalizer.normalize(email);
        if (!anyScope && !target.equals(EmailNormalizer.normalize(callerEmail))) {
            log.warn("deactivation refused: the caller may only deactivate their own account");
            throw new ForbiddenException("You can only deactivate your own account");
        }
        Member member = memberRepository.deactivate(target, clock.instant());
        if (member == null) {
            log.warn("deactivation refused: no such member");
            throw new NotFoundException("Member not found");
        }
        sessionRepository.deleteByUserId(member.getId());
        log.info("member {} deactivated", member.getId());
    }
}
