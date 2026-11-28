import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public class ObserverTest {
    private static void comprobar(boolean condicion, String mensaje) {
        if (!condicion) throw new AssertionError(mensaje);
    }

    public static void main(String[] args) {
        var sujeto = new ObservableDemo();
        var eventos = new ArrayList<String>();
        Consumer<String> primero = v -> eventos.add("A:" + v);
        Consumer<String> segundo = v -> eventos.add("B:" + v);
        sujeto.publicar("sin oyentes");
        comprobar(eventos.isEmpty(), "publicación sin oyentes");
        sujeto.suscribir(primero);
        sujeto.suscribir(segundo);
        sujeto.publicar("1");
        sujeto.retirar(primero);
        sujeto.publicar("2");
        comprobar(eventos.equals(List.of("A:1","B:1","B:2")), "orden y retiro");

        var otro = new ObservableDemo();
        var vistos = new ArrayList<String>();
        Consumer<String> posterior = vistos::add;
        otro.suscribir(v -> otro.retirar(posterior));
        otro.suscribir(posterior);
        otro.publicar("actual");
        otro.publicar("siguiente");
        comprobar(vistos.equals(List.of("actual")), "snapshot de suscriptores");
        System.out.println("Observer PASS");
    }
}
