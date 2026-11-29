package kitchen.sink.demo.service;

import kitchen.sink.demo.dto.request.RegistrationRequest;
import kitchen.sink.demo.dto.response.RegistrationResponse;

public interface MemberService {
    public RegistrationResponse registerUser(RegistrationRequest request) ;
    public void deactivate(String email, String callerEmail, boolean anyScope);
}
