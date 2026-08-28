package support.architecture;

public record ClassDependency(String source, String target, String targetModule) {
    @Override
    public String toString() {
        return source + " -> " + target;
    }
}
