record PackageNode(String id, String version) {
    PackageNode(String id) {
        this(id, "");
    }

    String label() {
        return version.isEmpty() ? id : id + " " + version;
    }
}
