public class Main {
    public static void main(String[] args) {
        try {
            run(Options.parse(args));
        } catch (Exception e) {
            System.err.println("Ошибка: " + e.getMessage());
            System.exit(1);
        }
    }

    static void run(Options options) throws Exception {
        if (options.flag("help")) {
            System.out.println("Main --package ID --repository PATH_OR_URL [--test] [--filter TEXT]");
            return;
        }
        if (options.flag("show-config")) {
            options.print();
            return;
        }
        System.out.println("Базовый прототип запущен. Параметры:");
        options.print();
    }
}