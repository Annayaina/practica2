public class Main {
    public static void main(String[] args) {
        try {
            Options.parse(args).print();
        } catch (Exception e) {
            System.err.println("Ошибка: " + e.getMessage());
            System.exit(1);
        }
    }
}
