import java.util.Scanner;

public class ScannerDemo {

    public static void main(String[] args) {
        try (Scanner scanner = new Scanner("21\nSol\n")) {
            int cantidad = scanner.nextInt();
            scanner.nextLine();
            String nombre = scanner.nextLine();
            System.out.println(cantidad);
            System.out.println(nombre);
        }
    }
}
