package kitchen.sink.member.service.impl;

import kitchen.sink.member.dto.request.MemberRequest;
import kitchen.sink.member.dto.response.HomePage;
import kitchen.sink.member.dto.response.MemberResponse;
import kitchen.sink.member.dto.response.PaginatedResponse;
import kitchen.sink.member.exception.MemberNotFoundException;
import kitchen.sink.member.service.MemberService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class HomePageServiceImplTest {

    @Mock MemberService memberService;
    @InjectMocks HomePageServiceImpl service;

    static final MemberResponse ANN = new MemberResponse("Ann", "Lee", "1234567890", "ann@example.com", "Ann Lee");
    static final PaginatedResponse<MemberResponse> PAGE = new PaginatedResponse<>(List.of(ANN), 10, 1, 1, 1);

    @Test
    @DisplayName("a caller with profile:view:any gets the member list")
    void load_includesTheMembers_forProfileViewAny() {
        when(memberService.findByEmail("ann@example.com")).thenReturn(ANN);
        when(memberService.getMembers(new MemberRequest(1, 10))).thenReturn(PAGE);

        HomePage page = service.load("ann@example.com", List.of("PROFILE:VIEW:ANY"), 1, 10);

        assertThat(page).isEqualTo(new HomePage("Ann Lee", 10, PAGE));
    }

    @Test
    @DisplayName("any other caller gets no member list (the list is never read)")
    void load_leavesOutTheMembers_withoutProfileViewAny() {
        when(memberService.findByEmail("ann@example.com")).thenReturn(ANN);

        HomePage page = service.load("ann@example.com", List.of("profile:view:self"), 1, 10);

        assertThat(page).isEqualTo(new HomePage("Ann Lee", null, null));
        verify(memberService).findByEmail("ann@example.com");
        verifyNoMoreInteractions(memberService);
    }

    @Test
    @DisplayName("the page size is kept between 1 and 50 and the page number at 1 or more")
    void load_clampsThePaging() {
        when(memberService.findByEmail("ann@example.com")).thenReturn(ANN);
        when(memberService.getMembers(new MemberRequest(1, 50))).thenReturn(PAGE);
        when(memberService.getMembers(new MemberRequest(3, 1))).thenReturn(PAGE);

        assertThat(service.load("ann@example.com", List.of("profile:view:any"), -4, 500).pageSize()).isEqualTo(50);
        assertThat(service.load("ann@example.com", List.of("profile:view:any"), 3, 0).pageSize()).isEqualTo(1);
    }

    @Test
    @DisplayName("a signed-in caller with no member record is refused with MemberNotFoundException")
    void load_throws_whenThereIsNoMemberRecord() {
        when(memberService.findByEmail("ghost@example.com")).thenThrow(new MemberNotFoundException("not found"));
        when(memberService.findByEmail("none@example.com")).thenReturn(null);

        assertThatThrownBy(() -> service.load("ghost@example.com", List.of(), 1, 10))
                .isInstanceOf(MemberNotFoundException.class);
        assertThatThrownBy(() -> service.load("none@example.com", List.of(), 1, 10))
                .isInstanceOf(MemberNotFoundException.class);
    }
}
