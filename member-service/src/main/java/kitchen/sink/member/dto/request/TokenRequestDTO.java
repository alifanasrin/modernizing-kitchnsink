package kitchen.sink.member.dto.request;

/**
 * The body of the token call to auth-service ({@code POST /oauth2/token}, JSON, camelCase fields): the
 * authorization-code grant with the PKCE verifier. Describes itself with the code and the verifier hidden.
 */
public record TokenRequestDTO(String grantType, String code, String clientId, String codeVerifier) {

    public static final String AUTHORIZATION_CODE = "authorization_code";

    /** The authorization-code grant of this client. */
    public static TokenRequestDTO authorizationCode(String code, String clientId, String codeVerifier) {
        return new TokenRequestDTO(AUTHORIZATION_CODE, code, clientId, codeVerifier);
    }

    @Override
    public String toString() {
        return "TokenRequestDTO[grantType=" + grantType + ", clientId=" + clientId + ", code=***, codeVerifier=***]";
    }
}
