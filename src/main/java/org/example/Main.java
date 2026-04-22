package org.example;


import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import static java.nio.charset.StandardCharsets.UTF_8;

//TIP To <b>Run</b> code, press <shortcut actionId="Run"/> or
// click the <icon src="AllIcons.Actions.Execute"/> icon in the gutter.
public class Main {
    private static final String ARCHIVO_ENTRADA = "src/main/java/org/example/datos/envios_entrada.csv";
    private static final String ARCHIVO_VALIDOS = "src/main/java/org/example/datos/envios_validos.csv";
    private static final String ARCHIVO_ERRORES = "src/main/java/org/example/datos/errores.log";
    private static final String ARCHIVO_RESUMEN = "src/main/java/org/example/datos/resumen_kilos.txt";
    private static final String CARPETA_PROCESADOS = "src/main/java/org/example/datos/procesados";
    ///  Caracter separador del CSV. En este proyecto usaremos ";" en vez de ","
    private static final String SEPARADOR = ";";


    static void main() {
        System.out.println("===============================================");
        System.out.println("Sistema de Procesamiento - Logistica Global S.A");
        System.out.println("===============================================");

        procesarArchivo();
    }

    /// METODO PRINCIPAL DE PROCESAMIENTO
    private static void procesarArchivo() {
        /// 1. Verificamos que existe la estructura de carpetas
        /// La clase File nos permite trabajar con rutas del sistema de archivos
        ///  sin aún abrir ningún archivo.
        verificarEstructuraCarpetas();

        /// 2. Verificamos que el archivo de entrada existe antes de intentar abrirlo
        File archivoEntrada = new File(ARCHIVO_ENTRADA);

        if (!archivoEntrada.exists() || !archivoEntrada.isFile()) {
            System.err.println("ERROR: Archivo no encontrado -> " + ARCHIVO_ENTRADA);
            System.err.println("Ruta esperada: " + archivoEntrada.getAbsolutePath());
            System.err.println("Por favor, coloque el archivo en la carpeta 'datos/' y vuelva a ejecutar.");
            return;
        }

        System.out.println("Archivo de entrada encontrado: " + ARCHIVO_ENTRADA);
        System.out.println("Iniciando procesamiento...\n");

        /// -----------------------------------------
        // PASO 3: Aquí se implementaría la lógica de lectura del CSV, validación de datos,
        // para poder acceder a ellas después (en el caso de mover el archivo)

        // Variable para acumular el total de kilos procesados
        // Usamos double para permitir decimales, aunque en este caso podríamos usar int si solo se manejan kilos enteros
        double totalKilos = 0.0;

        // Contadores para el informe final de procesamiento
        int lineasProcesadas = 0;
        int lineasValidas = 0;
        int lineasInvalidas = 0;

        boolean procesoExitoso = false; // Variable para imdicar si el proceso fue con exito o no, se usara para escribir el resumen de kilos al final del proceso, solo si el proceso fue exitoso, es decir, no hubo errores fatales que impidieran completar el procesamiento del archivo.

        ///  PASO 4: try-with-resources para manejar la apertura y cierre automático de archivos
        /// Esta es la forma CORRECTA y MODERNA de trabajar con archivos en Java.
        /// Garantiza que los recursos se cierren automáticamente, incluso si ocurre una excepción.
        /// Sin try-with-resources, tendríamos que cerrar manualmente cada recurso, lo cual es propenso a errores (olvidar cerrar, cerrar en el orden incorrecto, etc.)

        try (
                /// ##### RECURSO 1: Archivo de entrada para lectura
                // FileReader - Abrir el archivo de entrada para lectura.
                // Es lento para archivos grandes porque hace una llamada al sistema operativo para cada
                // carácter leído. Por eso lo envolvemos en un BufferedReader.

                /// BufferedReader - Permite leer el archivo línea por línea, lo que es mucho más eficiente.
                /// Además, tiene un mé_todo readLine() que facilita la lectura de líneas completas.
                BufferedReader lector = new BufferedReader(
                        new FileReader(archivoEntrada, StandardCharsets.UTF_8)
                );


                /// #### RECURSO 2: PrintWriter para escribir el archivo de envíos válidos
                // PrintWriter - Permite escribir texto de forma sencilla. Tiene métodos como println() que facilitan la escritura de líneas completas.
                // Usamos UTF-8 para evitar problemas con caracteres especiales.

                /// FileWriter - Si quisiéramos escribir sin BufferedWriter, podríamos usar FileWriter directamente, pero PrintWriter nos da más comodidad para escribir texto.
                /// append = false (sobrescribe el archivo cada vez que se ejecuta el programa). Si fuera true, agregaría al final del archivo en lugar de sobrescribirlo.
                // autoFlush = true (hace que cada llamada a println() se escriba inmediatamente en el archivo, sin necesidad de llamar a flush() manualmente).
                PrintWriter escritorValidos = new PrintWriter(
                        new FileWriter(ARCHIVO_VALIDOS, java.nio.charset.StandardCharsets.UTF_8, false), true
                );

                /// #### RECURSO 3: PrintWriter para escribir el archivo de errores
                // Mismo concepto que el anterior. El segundo parámetro de FileWriter es (true)
                // para habilitar el modo append, lo que significa que si el archivo ya existe, se agregarán los nuevos errores al final del archivo en lugar de sobrescribirlo.
                PrintWriter escritorErrores = new PrintWriter(
                        new FileWriter(ARCHIVO_ERRORES, java.nio.charset.StandardCharsets.UTF_8, true), true
                );
        ) {
            /// --- INICIO DEL BLOQUE DE PROCESAMIENTO ---
            /// Escribimos una cabecera en el log de errores para identificar la sesión.
            // DateTimeFormatter define el PATRÓN de formato de la fecha
            DateTimeFormatter formato = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
            String fechaHoraActual = LocalDateTime.now().format(formato); // 2026-03-25 14:30:45

            escritorErrores.println("=================================================");
            escritorErrores.println("--- Procesamiento iniciado: " + fechaHoraActual + " ---");
            escritorErrores.println("=================================================");

            // Escribimos la cabecera del CSV de salida.
            escritorValidos.println("ID_Envio; Destino; Kilos; Estado");

            ///  BUCLE PRINCIPAL DE LECTURA
            ///  readLine() devuelve null cuando se llega al final del archivo, por eso usamos esa condición para terminar el bucle.
            //
            // El patrón (linea = br.readLine()) != null es común en Java para leer archivos línea por línea.
            // 1. Lee la línea y la asigna a la variable 'linea'.
            // 2. Comprueba si es null (fin del archivo)
            // 3. Si no es null, entra al bloque del bucle para procesar esa línea.

            String linea;
            int numeroLinea = 0; // Contador para llevar el número de línea actual (útil para mensajes de error)

            try {
                while ((linea = lector.readLine()) != null) {
                    numeroLinea++;

                    /// trim() elimina espacios en blanco al inicio y al final de la línea, lo que ayuda a evitar errores de formato.
                    linea = linea.trim();

                    // Si la línea está vacía (línea en blanco en el CSV), la ignoramos
                    if (linea.isEmpty()) {
                        continue; // Salta a la siguiente iteración del bucle
                    }

                    //Ignoramos la línea de cabecera si el CSV la tiene.
                    // Esto sirve para evitar que la cabecera se procese como un envío válido o inválido.
                    if (linea.startsWith("ID_Envio")) {
                        continue;
                    }

                    lineasProcesadas++;

                    /// ----- VALIDACIÓN DE CADA LÍNEA -----
                    Resultado resultado = validarYProcesarLinea(
                            linea, numeroLinea, escritorValidos, escritorErrores
                    );

                    // Acumulacion de resultados
                    //Si es true entra en el if, si esfalse entra en el else
                    if (resultado.esValida) {
                        lineasValidas++;
                        //Acumulamos los kilos validos para el resumen final
                        totalKilos += resultado.kilos;
                    } else {
                        lineasInvalidas++;
                    }
                }

                ///  === FIN DEL BUCLE LECTURA ===
                // Escribimos el resumen de kilos en el archivo de texto

                procesoExitoso = true;

                // Cerramos la sesion en el log de errores
                escritorErrores.println("=================================================");
                escritorErrores.println("--- Procesamiento finalizado: " + LocalDateTime.now().format(formato) + " ---");
                escritorErrores.println("Total líneas procesadas: " + lineasProcesadas);
                escritorErrores.println("Líneas válidas: " + lineasValidas);
                escritorErrores.println("Líneas inválidas: " + lineasInvalidas);
                escritorErrores.println("Total kilos procesados: " + totalKilos);
                escritorErrores.println("=================================================");


                /// Mensaje en consola con el resultado
                System.out.println("\n=== Resumen del procesamiento ===");
                System.out.println("Total líneas procesadas: " + lineasProcesadas);
                System.out.println("Líneas válidas: " + lineasValidas);
                System.out.println("Líneas inválidas: " + lineasInvalidas);
                System.out.println("Total kilos procesados: " + totalKilos);


            } catch (Exception e) {
                escritorErrores.println("ERROR FATAL: Ocurrió un error inesperado durante el procesamiento.");
                escritorErrores.println("Detalles del error: " + "Línea de error " + numeroLinea + e.getMessage());
                e.printStackTrace(escritorErrores); // Escribe la traza completa del error en el log
            }

        } catch (Exception e) {
            throw new RuntimeException("Fallo al procesar el archivo de entrada '" + ARCHIVO_ENTRADA + "'", e);
        }
    }

    private static void verificarEstructuraCarpetas() {
        /// IMPORTANTE: File solo representa la RUTA, no abre ni crea nada todavía
        File carpetaDatos = new File("datos");

        if (!carpetaDatos.exists() || !carpetaDatos.isDirectory()) {
            boolean created = carpetaDatos.mkdir();

            if (created) {
                System.out.println("Carpeta 'datos/' creada automaticamente.");
            } else {
                System.err.println("ADVERTENCIA: No se pudo crear la carpeta 'datos/'.");
            }

        }


    }


    /**
     * VALIDA Y PROCESA UNA LINEA DEL CSV y la escribe en el archivo correspondiente.
     *
     * @param linea           La linea del CSV a validar y procesar
     * @param numeroLinea
     * @param escritorValidos
     * @param escritorErrores
     * @return un objeto Resultado que indica si la linea es valida y los kilos procesados
     */
    private static Resultado validarYProcesarLinea(String linea, int numeroLinea, PrintWriter escritorValidos, PrintWriter escritorErrores) {

        String[] campos = linea.split(SEPARADOR);

        if (campos.length != 4) {
            // Registramos error en el log
            registrarError(escritorErrores, numeroLinea, linea, "Número incorrecto de campos. Se esperaban 4 pero se encontraron " + campos.length);

            return new Resultado(false, 0.0);
        }

        ///  Extraemos y limpiamos cada campo para su validacion posterior

        String idEnvio = campos[0].trim();
        String destino = campos[1].trim();
        String kilosStr = campos[2].trim();
        String estado = campos[3].trim();

        //----------------------------------
        //VALIDACION 2: CAMPOS VACIOS
        //Ningun campo puedeestar vacio
        //-----------------------------------

        // == != || && !valor  = COMPARADORES

        if (idEnvio.isEmpty() || destino.isEmpty() || kilosStr.isEmpty() || estado.isEmpty()) {
            registrarError(escritorErrores, numeroLinea, linea, "Uno o más campos están vacíos. Todos los campos son obligatorios.");
        }

        //-----------------------------------
        //VALIDACION 3: El campo kilos debe ser un numero decimal valido
        //-----------------------------------

        double kilos;
        // String kilosStr;

        /*
        1. paso 1 declaramos variable kilosStr
        2. kilos
        3. kilos = null, pero en el try relleno kilos con los datos parseados en kilosStr, si el parseo falla, se lanza una excepcion y se captura en el catch, donde se registra el error y se retorna un resultado indicando que la linea es invalida.
        4. kilos != null sino que es un numero decimal valido, o sea, si el parseo es exitoso, kilos tendra el valor del numero decimal parseado de kilosStr.
         */

        try {
            kilos = Double.parseDouble(kilosStr);

            if (kilos <= 0) {
                registrarError(escritorErrores, numeroLinea, linea, "El campo 'Kilos' debe ser un número positivo mayor que cero.");
                return new Resultado(false, 0.0);
            }

        } catch (NumberFormatException e) {
            registrarError(escritorErrores, numeroLinea, linea, "El campo 'Kilos' no es un número decimal válido.");
            return new Resultado(false, 0.0);
        }

        //------------------------
        //Si llegamos aqui, la linea ha pasado TODAS las validaciones
        //La escribimos en el archivo de envios validos y retornamos un resultado indicando que la linea es valida y los kilos procesados.
        //------------------------
        escritorValidos.println(idEnvio + SEPARADOR + destino + SEPARADOR + kilos + SEPARADOR + estado);


        return new Resultado(true, kilos);
    }

    /**
     * Escribe una linea de error en el archivo errores.log con formato estandar.
     *
     * @param escritorErrores El PrintWriter para escribir en el archivo de errores
     * @param numeroLinea     El numero de linea donde se encontro el error (para facilitar la identificacion del error)
     * @param lineaOriginal   la linea original del CSV que causo el error
     * @param motivo          El motivo del error (descripcion clara del problema encontrado)
     */
    /// ----- FUNCION ----
    private static void registrarError(PrintWriter escritorErrores, int numeroLinea, String lineaOriginal, String motivo) {
        DateTimeFormatter formato = DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm:ss");
        String timestamp = LocalDateTime.now().format(formato);

        // Escribimos una línea de log con formato estructurado:
        // [TIMESTAMP] | Línea N | Motivo | Contenido original
        escritorErrores.println("[" + timestamp + "] | Línea " + numeroLinea
                + " | ERROR: " + motivo
                + " | Contenido: '" + lineaOriginal + "'");

        // También imprimimos un mensaje en la consola para informar al usuario
        System.out.println("  [!] Línea " + numeroLinea + " rechazada: " + motivo);

    }

    ///  ---- CLASE RESULTADO
    private static class Resultado {
        boolean esValida;
        double kilos;

        public Resultado(boolean esValida, double kilos) {
            this.esValida = esValida;
            this.kilos = kilos;
        }
    }
}
