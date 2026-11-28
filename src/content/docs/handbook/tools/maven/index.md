---
title: "Maven y entorno Java"
description: "Estructura, dependencias, plugins, configuración y diagnóstico del build."
---

## Qué hace Maven

Maven es una herramienta de automatización de construcción de proyectos. Un build es el proceso que transforma el código fuente en una salida utilizable, normalmente mediante compilación, pruebas y empaquetado. Una dependencia es un componente externo que el proyecto necesita; Maven resuelve sus versiones y descarga artefactos según pom.xml (Project Object Model), un archivo [XML](/handbook/java/javafx/xml-and-fxml/) de configuración. No instala el servidor MariaDB ni reemplaza al [JDK](/handbook/java/programming/). Un artefacto es una unidad distribuible, por ejemplo un JAR, identificada por groupId (grupo), artifactId (nombre) y version (versión).

## Estructura de proyecto

```text
libros-app/
├── pom.xml
├── src/main/java/
│   ├── app/Main.java
│   ├── model/Libro.java
│   ├── database/DatabaseConnection.java
│   ├── dao/
│   └── controller/
└── src/main/resources/
    └── view/libro.fxml
```

Maven incorpora los recursos al [classpath](/handbook/java/packages-and-imports/), las ubicaciones donde Java busca clases y recursos. Por eso getResource("/view/libro.fxml") puede encontrar el FXML tras compilar.

## POM de referencia

Baseline del curso: Java 21, JavaFX 21.0.6, MariaDB Connector/J 3.5.11. El ejemplo es no modular y corresponde exactamente al módulo JDBC/JavaFX que se construye y prueba en CI. Incluye JUnit y Surefire para ejecutar las pruebas de integración. Las versiones se mantienen alineadas con las guías docentes; no son una afirmación de que sean las más recientes. El árbol anterior es ilustrativo: el módulo real usa las clases y recursos de los ejemplos canónicos, no esa estructura de paquetes exacta.

<!-- example:maven-reference-jdbc-pom -->
```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 https://maven.apache.org/xsd/maven-4.0.0.xsd">
    <modelVersion>4.0.0</modelVersion>
    <groupId>cl.adumun.academy</groupId>
    <artifactId>handbook-jdbc</artifactId>
    <version>1.0.0</version>
    <properties>
        <maven.compiler.release>21</maven.compiler.release>
        <project.build.sourceEncoding>UTF-8</project.build.sourceEncoding>
        <javafx.version>21.0.6</javafx.version>
    </properties>
    <dependencies>
        <dependency>
            <groupId>org.openjfx</groupId><artifactId>javafx-controls</artifactId>
            <version>${javafx.version}</version>
        </dependency>
        <dependency>
            <groupId>org.openjfx</groupId><artifactId>javafx-fxml</artifactId>
            <version>${javafx.version}</version>
        </dependency>
        <dependency>
            <groupId>org.mariadb.jdbc</groupId>
            <artifactId>mariadb-java-client</artifactId>
            <version>3.5.11</version>
        </dependency>
        <dependency>
            <groupId>org.junit.jupiter</groupId>
            <artifactId>junit-jupiter</artifactId>
            <version>5.11.4</version>
            <scope>test</scope>
        </dependency>
    </dependencies>
    <build>
        <plugins>
            <plugin>
                <groupId>org.apache.maven.plugins</groupId>
                <artifactId>maven-compiler-plugin</artifactId>
                <version>3.13.0</version>
            </plugin>
            <plugin>
                <groupId>org.apache.maven.plugins</groupId>
                <artifactId>maven-surefire-plugin</artifactId>
                <version>3.5.2</version>
                <configuration>
                    <failIfNoTests>true</failIfNoTests>
                    <forkedProcessTimeoutInSeconds>240</forkedProcessTimeoutInSeconds>
                    <systemPropertyVariables><prism.order>sw</prism.order></systemPropertyVariables>
                </configuration>
            </plugin>
        </plugins>
    </build>
</project>
```

## Comandos

| Comando | Propósito |
| --- | --- |
| java -version | Identificar Java disponible |
| mvn -version | Verificar Maven y JDK que utiliza |
| mvn clean compile | Limpiar y compilar fuentes |
| mvn dependency:tree | Inspeccionar dependencias |
| mvn test | Ejecutar pruebas configuradas |
| mvn javafx:run | Iniciar JavaFX si el plugin está configurado; no está configurado en este POM |
| mvn package | Empaquetar según el proyecto |

## Dependencias, plugins y ciclo de vida · complementario

Una dependencia aporta clases al proyecto; un plugin ejecuta tareas del build. No son intercambiables. Una dependencia directa se declara en el POM; una transitiva es requerida por otra dependencia. Un scope determina en qué etapas está disponible. Maven resuelve dependencias directas y transitivas y puede utilizar el repositorio local para evitar nuevas descargas.

| Concepto | Comportamiento |
| --- | --- |
| compile | Scope por defecto; disponible al compilar y ejecutar |
| runtime | Disponible en ejecución y pruebas, no en compilación principal |
| test | Solo para compilación/ejecución de pruebas |
| provided | Compilación y pruebas; el entorno aporta el artefacto en ejecución |
| compile, test, package, verify | Fases del ciclo de vida default; al ejecutar una fase se recorren las previas |
| clean | Ciclo separado que elimina salidas del build |

Para diagnosticar un proyecto, ejecuta desde la carpeta que contiene pom.xml:

```bash
mvn -version
mvn help:effective-pom
mvn dependency:tree
mvn clean compile
```

El POM efectivo combina configuración heredada y perfiles activos. dependency:tree muestra dependencias resueltas, no comprueba una conexión a MariaDB. Si falta una clase, verifica su dependencia y scope antes de cambiar versiones al azar. Fijar versiones de dependencias y plugins mejora la repetibilidad, pero no garantiza por sí solo un build hermético.

## Configurar credenciales locales

Configura DB_USER y DB_PASSWORD en la ejecución del IDE o proceso Java. Evita fijarlas en pom.xml y no subas archivos locales con secretos. La configuración debe estar disponible para el proceso que ejecuta Maven o Main.

## Diagnóstico

Invalid target release: Maven está usando un JDK incompatible. Package javafx does not exist: revisa dependencias, importación del proyecto y errores previos de resolución. No suitable driver: revisa el conector y prefijo JDBC. FXML no encontrado: verifica src/main/resources y el nombre exacto del archivo.

## Comprobación

Ejecuta mvn -version y mvn clean compile desde `examples/java/handbook/maven/jdbc`. Para iniciar la aplicación, sigue los comandos de classpath de [JavaFX, DAO y MariaDB](/handbook/java/jdbc/javafx-integration/). El goal javafx:run requiere configurar el plugin JavaFX Maven; no forma parte de este POM. Un build correcto no certifica que MariaDB esté disponible: prueba la conexión por separado.

## De las fuentes al artefacto

```text
pom.xml → resolución de dependencias
                     │
src/main/java ──────► compile ──► target/classes
src/main/resources ─────────────► recursos de ejecución
src/test/java ──────► test ─────► resultados de pruebas
                     │
                   package ────► artefacto
```

La configuración del POM declara las coordenadas del proyecto, dependencias, propiedades y plugins. El classpath se construye según la fase y el scope. El repositorio local contiene artefactos descargados e instalados; no es el repositorio Git del código.

### Distinguir fase y goal

mvn test invoca una fase del ciclo de vida y ejecuta las fases anteriores necesarias. mvn dependency:tree invoca un goal de un plugin para inspeccionar el grafo de dependencias. mvn javafx:run invoca el goal de ejecución del plugin JavaFX. No son tres maneras equivalentes de compilar.

### Caso de diagnóstico

Si javac compila un ejemplo simple pero Maven informa Invalid target release, compara el JDK que reportan java -version y mvn -version. Si Maven compila pero la aplicación no conecta con la base, el fallo pertenece a otra frontera. Consulta [diagnóstico](/handbook/troubleshooting/) antes de agregar dependencias que no necesita el proyecto.

## Proyecto Maven ejecutable de referencia

El repositorio incluye `examples/java/handbook/maven/json-junit/pom.xml`: un proyecto real Java 21 no modular con fuentes en src/main/java y pruebas en src/test/java. Desde su carpeta, `mvn -B -ntp clean test` resuelve dependencias, compila y ejecuta JUnit. Consulta los informes de Surefire y compara con las fichas de serialización JSON y JUnit. No necesita JavaFX ni una base de datos; el POM JDBC/JavaFX de referencia anterior se verifica con `xvfb-run -a bash scripts/test-jdbc-mariadb.sh` desde la raíz, que prepara el servidor desechable y ejecuta sus pruebas. Los comandos help:effective-pom y dependency:tree son ejercicios de diagnóstico, no pruebas de conexión.

## Conceptos relacionados

- [JavaFX](/handbook/java/javafx/)
- [Conexión JDBC](/handbook/java/jdbc/connection/)
- [Diagnóstico](/handbook/troubleshooting/)

## Documentación oficial

- [Introducción a Maven](https://maven.apache.org/guides/getting-started/index.html)
- [OpenJFX con Maven](https://openjfx.io/openjfx-docs/)
- [MariaDB Connector/J](https://mariadb.com/docs/connectors/mariadb-connector-j/installing-mariadb-connectorj)

## Practicar en Academic Labs

- [Laboratorio guiado JDBC y DAO](https://academic-labs.adumun.cl/activities/dsy1102-jdbc-dao-guiado/)
- [Microdesafíos](https://academic-labs.adumun.cl/activities/dsy1102-jdbc-microdesafios/)
