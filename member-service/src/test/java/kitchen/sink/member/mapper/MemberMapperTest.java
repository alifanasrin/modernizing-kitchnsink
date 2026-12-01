package kitchen.sink.member.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import kitchen.sink.member.dto.response.MemberResponse;
import kitchen.sink.member.entity.Member;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

class MemberMapperTest {

    final MemberMapper mapper = Mappers.getMapper(MemberMapper.class);

    @Test
    @DisplayName("toResponse copies the public fields, never the id, and joins the names into fullName")
    void toResponse_mapsTheMemberToItsResponse() {
        Member member = new Member("id-1", "ann@example.com", "1234567890", "Ann", "Lee");

        assertThat(mapper.toResponse(member))
                .isEqualTo(new MemberResponse("Ann", "Lee", "1234567890", "ann@example.com", "Ann Lee"));
    }
}
