package protocol;

public final class ProtocolVersion {
    public static final int CURRENT = 1;

    private ProtocolVersion() {
    }

    public static boolean supports(int version) {
        return version == CURRENT;
    }
}
