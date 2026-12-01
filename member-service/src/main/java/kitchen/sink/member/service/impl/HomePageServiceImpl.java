package kitchen.sink.member.service.impl;

import kitchen.sink.member.dto.request.MemberRequest;
import kitchen.sink.member.dto.response.HomePage;
import kitchen.sink.member.dto.response.MemberResponse;
import kitchen.sink.member.exception.MemberNotFoundException;
import kitchen.sink.member.service.HomePageService;
import kitchen.sink.member.service.MemberService;
import org.springframework.stereotype.Service;

import java.util.Collection;

@Service
public class HomePageServiceImpl implements HomePageService {

    private static final String VIEW_ALL_MEMBERS = "profile:view:any";
    private static final int MAX_PAGE_SIZE = 50;

    private final MemberService memberService;

    public HomePageServiceImpl(MemberService memberService) {
        this.memberService = memberService;
    }

    @Override
    public HomePage load(String email, Collection<String> authorities, int pageNo, int pageSize) {
        MemberResponse response = memberService.findByEmail(email);
        if(response == null){
            throw new MemberNotFoundException("Member not found");
        }
        if (authorities.stream().noneMatch(VIEW_ALL_MEMBERS::equalsIgnoreCase)) {
            return new HomePage(response.fullName(), null, null);
        }
        int size = Math.clamp(pageSize, 1, MAX_PAGE_SIZE);
        return new HomePage(response.fullName(), size, memberService.getMembers(new MemberRequest(Math.max(1, pageNo), size)));
    }

}
