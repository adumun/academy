import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public class ObservableDemo {

    private final List<Consumer<String>> observadores =
            new ArrayList<>();

    public void suscribir(Consumer<String> observador) {
        observadores.add(observador);
    }

    public void retirar(Consumer<String> observador) {
        observadores.remove(observador);
    }

    public void publicar(String valor) {
        for (Consumer<String> observador :
                List.copyOf(observadores)) {
            observador.accept(valor);
        }
    }

    public static void main(String[] args) {
        ObservableDemo sujeto = new ObservableDemo();
        Consumer<String> observador = System.out::println;

        sujeto.suscribir(observador);
        sujeto.publicar("Cambio");
        sujeto.retirar(observador);
    }
}
