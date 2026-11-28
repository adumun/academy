public class ScannerFragmentsTest {
    public static void main(String[] args) {
        // snippet:retry:start
        try (java.util.Scanner lector = new java.util.Scanner("abc\n21\n")) {
            while (lector.hasNextLine()) {
                String entrada = lector.nextLine().strip();
                try {
                    int numero = Integer.parseInt(entrada);
                    System.out.println(numero);
                    break;
                } catch (NumberFormatException exception) {
                    System.out.println("Entero invalido");
                }
            }
        }
        // snippet:retry:end
    }
}
