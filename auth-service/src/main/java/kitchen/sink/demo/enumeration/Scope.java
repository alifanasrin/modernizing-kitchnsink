package kitchen.sink.demo.enumeration;

import java.util.Arrays;
import java.util.Optional;

/** How far a role's permissions reach: only the caller's own member ({@code SELF}) or any member ({@code ANY}). */
public enum Scope {
    SELF("self"),
    ANY("any");

    private final String claim;

    Scope(String claim) {
        this.claim = claim;
    }

    /** The value used in the token's {@code scope} claim and as the suffix of an authority. */
    public String claim() {
        return claim;
    }

    public static Optional<Scope> fromClaim(String value) {
        return Arrays.stream(values()).filter(s -> s.claim.equals(value)).findFirst();
    }

    /** The wider of the two scopes. */
    public Scope widest(Scope other) {
        return this == ANY || other == ANY ? ANY : SELF;
    }
}
