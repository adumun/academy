import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

public class IgualdadDemo {

    static final class Coordenada {
        private final int coordenadaX;
        private final int coordenadaY;

        Coordenada(int coordenadaX, int coordenadaY) {
            this.coordenadaX = coordenadaX;
            this.coordenadaY = coordenadaY;
        }

        @Override
        public boolean equals(Object otro) {
            if (this == otro) {
                return true;
            }
            if (!(otro instanceof Coordenada coordenada)) {
                return false;
            }
            return coordenadaX == coordenada.coordenadaX
                    && coordenadaY == coordenada.coordenadaY;
        }

        @Override
        public int hashCode() {
            return Objects.hash(coordenadaX, coordenadaY);
        }
    }

    public static void main(String[] args) {
        Coordenada primero = new Coordenada(2, 3);
        Coordenada segundo = new Coordenada(2, 3);
        Set<Coordenada> puntos = new HashSet<>();
        puntos.add(primero);
        puntos.add(segundo);
        System.out.println(primero == segundo);
        System.out.println(primero.equals(segundo));
        System.out.println(puntos.size());
    }
}
