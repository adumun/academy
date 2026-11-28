import java.util.HashMap;
import java.util.HashSet;
import java.util.List;

public class IgualdadTest {
    private static void comprobar(boolean condicion, String mensaje) {
        if (!condicion) throw new AssertionError(mensaje);
    }

    public static void main(String[] args) {
        var a = new IgualdadDemo.Coordenada(2, 3);
        var b = new IgualdadDemo.Coordenada(2, 3);
        var c = new IgualdadDemo.Coordenada(2, 3);
        var diferente = new IgualdadDemo.Coordenada(3, 2);
        comprobar(a == a && a.equals(a), "reflexividad");
        comprobar(a != b && a.equals(b) && b.equals(a), "identidad y simetría");
        comprobar(a.equals(b) && b.equals(c) && a.equals(c), "transitividad");
        comprobar(a.hashCode() == b.hashCode(), "hash coherente");
        comprobar(!a.equals(null) && !a.equals("2,3") && !a.equals(diferente), "desigualdad");
        comprobar(new HashSet<>(List.of(a,b,c,diferente)).size() == 2, "deduplicación");
        var mapa = new HashMap<IgualdadDemo.Coordenada, String>();
        mapa.put(a, "valor");
        comprobar("valor".equals(mapa.get(b)), "recuperación por clave equivalente");
        System.out.println("Igualdad PASS");
    }
}
