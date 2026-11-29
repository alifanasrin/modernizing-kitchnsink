package kitchen.sink.demo.dto.response;

/** A permission group in full: its name (for example {@code profile:view}), shortcode and description. */
public record PermissionDetail(String name, String shortcode, String description) {}
