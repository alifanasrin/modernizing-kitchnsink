package kitchen.sink.member.dto.response;

/** Auth-service's token response; {@code expiresIn} is the access token lifetime in seconds. */
public record TokenResponse(String accessToken, String tokenType, long expiresIn, String refreshToken,
                            String sessionId) {
    /** Describes the response with the tokens hidden. */
    @Override
    public String toString() {
        return "TokenResponse[tokens=***]";
    }
}
