package com.mendoza.graphics;

import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

import org.lwjgl.BufferUtils;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;



public class AppFlappyBird {

    // Tamano inicial de ventana.
    private static final int ANCHO = 900;
    private static final int ALTO = 700;

    // Posicion horizontal fija del pajaro en NDC.
    private static final float BIRD_X = -0.45f;
    // Tamano del pajaro.
    private static final float BIRD_ANCHO = 0.10f;
    private static final float BIRD_ALTO = 0.10f;
    // Fisica vertical.
    private static final float GRAVEDAD = -1.9f;
    private static final float IMPULSO_SALTO = 0.85f;
    private static final float VELOCIDAD_MAX_CAIDA = -1.8f;

    // Parametros de tuberias.
    private static final float TUBERIA_ANCHO = 0.18f;
    private static final float GAP_ALTO = 0.48f;
    private static final float VELOCIDAD_BASE = 0.62f;
    private static final float VELOCIDAD_MAXIMA = 1.40f;
    
    private static final float TIEMPO_SPAWN_BASE = 1.5f;
    private static final float TIEMPO_SPAWN_MINIMO = 0.65f;

    // Variables que cambiarán durante el juego
    private float velocidadTuberiasActual;
    private float tiempoEntreTuberiasActual;
    private int nivelActual;
    private static final float GAP_MIN_CENTRO = -0.45f;
    private static final float GAP_MAX_CENTRO = 0.45f;

    // Recursos OpenGL basicos.
    private long window;
    private int programa;
    private int vao;
    private int vbo;

    private int vaoTriangulo;
    private int vboTriangulo;
    private int vaoMontana;
    private int vboMontana;

    // Uniforms de transformacion y color.
    private int uOffsetLocation;
    private int uScaleLocation;
    private int uColorLocation;

    // Estado del jugador/juego.
    private float timerSpawn;
    private int puntaje;

    private boolean started;
    private boolean gameOver;
    private boolean prevR;

    private Jugador p1;
    private Jugador p2;
    private Jugador p3;

    private int texEmpezar;
    private int texGameOver;
    private int texInstrucciones;
    private int[] texNumeros = new int[10]; // Guardará las imágenes del 0 al 9

    private int uUsarTexturaLocation;

    // Gestor de audio
    private Audio audio;

    // Lista de obstaculos activos.
    private final List<Tuberia> tuberias = new ArrayList<>();
    // RNG para variar la posicion del gap.
    private final Random random = new Random();

    // Flujo principal de la aplicacion.
    public void run() {
        init();
        // Estado inicial listo para jugar.
        resetGame();
        loop();
        cleanup();
    }

    // Inicializa GLFW/OpenGL + shaders + geometria base.
    private void init() {
        // Arranque de GLFW.
        if (!GLFW.glfwInit()) {
            throw new IllegalStateException("No se pudo iniciar GLFW");
        }

        // Config de ventana/contexto.
        GLFW.glfwDefaultWindowHints();
        GLFW.glfwWindowHint(GLFW.GLFW_VISIBLE, GLFW.GLFW_FALSE);
        GLFW.glfwWindowHint(GLFW.GLFW_RESIZABLE, GLFW.GLFW_TRUE);
        GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MAJOR, 3);
        GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MINOR, 3);
        GLFW.glfwWindowHint(GLFW.GLFW_OPENGL_PROFILE, GLFW.GLFW_OPENGL_CORE_PROFILE);
        GLFW.glfwWindowHint(GLFW.GLFW_OPENGL_FORWARD_COMPAT, GLFW.GLFW_TRUE);

        // Crear ventana.
        window = GLFW.glfwCreateWindow(ANCHO, ALTO, "Flappy Bird OpenGL", 0, 0);
        if (window == 0) {
            throw new RuntimeException("No se pudo crear la ventana");
        }

        // Contexto + VSync + mostrar.
        GLFW.glfwMakeContextCurrent(window);
        GLFW.glfwSwapInterval(1);
        GLFW.glfwShowWindow(window);
        // Cargar funciones OpenGL.
        GL.createCapabilities();
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glEnable(GL11.GL_TEXTURE_2D);

        // Crear pipeline y geometría reutilizable.
        crearShaders();
        crearQuadBase();
        crearTrianguloBase();
        crearTrianguloMontanaBase();

        texEmpezar = TextRenderer.crearTexturaTexto("PULSA ESPACIO PARA JUGAR", 48, java.awt.Color.WHITE);
        texInstrucciones = TextRenderer.crearTexturaTexto("W/A/UP = SALTAR | R = REINICIAR", 32, java.awt.Color.WHITE);
        texGameOver = TextRenderer.crearTexturaTexto("GAME OVER", 72, java.awt.Color.RED);
    
        for(int i = 0; i < 10; i++) {
            texNumeros[i] = TextRenderer.crearTexturaTexto(String.valueOf(i), 64, java.awt.Color.YELLOW);
        }
        
        // Inicializar gestor de audio
        audio = new Audio();
    }

    /**
     * Crea shaders 2D:
     * - Vertex: transforma quad base con escala y offset.
     * - Fragment: color uniforme.
     */
    private void crearShaders() {
        String vertexSrc = """
            #version 330 core
            layout (location = 0) in vec3 aPos;
            layout (location = 1) in vec2 aTex;
            
            uniform vec2 uOffset;
            uniform vec2 uScale;
            
            out vec2 TexCoord;
            
            void main() {
                vec2 finalPos = (aPos.xy * uScale) + uOffset;
                gl_Position = vec4(finalPos, aPos.z, 1.0);
                TexCoord = aTex;
            }
            """;

        String fragmentSrc = """
            #version 330 core
            in vec2 TexCoord;
            out vec4 fragColor;
            
            uniform vec3 uColor;
            uniform sampler2D uTextura;
            uniform int uUsarTextura; // <-- Cambiado a INT para máxima compatibilidad
            
            void main() {
                if (uUsarTextura == 1) {
                    vec4 texColor = texture(uTextura, TexCoord);
                    fragColor = vec4(uColor, 1.0) * texColor;
                } else {
                    fragColor = vec4(uColor, 1.0);
                }
            }
            """;

        // Compilar vertex shader.
        int vertexShader = GL20.glCreateShader(GL20.GL_VERTEX_SHADER);
        GL20.glShaderSource(vertexShader, vertexSrc);
        GL20.glCompileShader(vertexShader);
        comprobarShader(vertexShader, "Vertex");

        // Compilar fragment shader.
        int fragmentShader = GL20.glCreateShader(GL20.GL_FRAGMENT_SHADER);
        GL20.glShaderSource(fragmentShader, fragmentSrc);
        GL20.glCompileShader(fragmentShader);
        comprobarShader(fragmentShader, "Fragment");

        // Link de programa.
        programa = GL20.glCreateProgram();
        GL20.glAttachShader(programa, vertexShader);
        GL20.glAttachShader(programa, fragmentShader);
        GL20.glLinkProgram(programa);

        if (GL20.glGetProgrami(programa, GL20.GL_LINK_STATUS) == GL11.GL_FALSE) {
            throw new RuntimeException("Error al enlazar programa: " + GL20.glGetProgramInfoLog(programa));
        }

        // Resolver uniforms.
        uOffsetLocation = GL20.glGetUniformLocation(programa, "uOffset");
        uScaleLocation = GL20.glGetUniformLocation(programa, "uScale");
        uColorLocation = GL20.glGetUniformLocation(programa, "uColor");
        // Uniforms relacionados con texturas
        uUsarTexturaLocation = GL20.glGetUniformLocation(programa, "uUsarTextura");
        int uTexturaLocation = GL20.glGetUniformLocation(programa, "uTextura");
        if (uOffsetLocation == -1 || uScaleLocation == -1 || uColorLocation == -1) {
            throw new RuntimeException("No se pudieron obtener uniforms del shader");
        }
        if (uUsarTexturaLocation == -1 || uTexturaLocation == -1) {
            throw new RuntimeException("No se pudieron obtener uniforms de textura del shader");
        }

        // Asociar el sampler `uTextura` a la unidad de textura 0.
        GL20.glUseProgram(programa);
        GL20.glUniform1i(uTexturaLocation, 0);
        GL20.glUseProgram(0);

        // Limpiar objetos shader temporales.
        GL20.glDeleteShader(vertexShader);
        GL20.glDeleteShader(fragmentShader);
    }

    // Verificacion de compilacion GLSL.
    private void comprobarShader(int shader, String tipo) {
        if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) == GL11.GL_FALSE) {
            throw new RuntimeException(tipo + " shader: " + GL20.glGetShaderInfoLog(shader));
        }
    }

    /**
     * Crea un rectangulo unitario centrado en origen:
     * - Rango x,y de -0.5 a +0.5.
     * - 2 triangulos (6 vertices).
     * Cualquier objeto 2D se dibuja escalando y moviendo este quad.
     */
    private void crearQuadBase() {
        // X, Y, Z, U, V (5 datos por vértice)
        float[] vertices = {
            -0.5f, -0.5f, 0.0f,  0.0f, 1.0f,
             0.5f, -0.5f, 0.0f,  1.0f, 1.0f,
             0.5f,  0.5f, 0.0f,  1.0f, 0.0f,

            -0.5f, -0.5f, 0.0f,  0.0f, 1.0f,
             0.5f,  0.5f, 0.0f,  1.0f, 0.0f,
            -0.5f,  0.5f, 0.0f,  0.0f, 0.0f
        };

        vao = GL30.glGenVertexArrays();
        GL30.glBindVertexArray(vao);

        vbo = GL15.glGenBuffers();
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vbo);

        java.nio.FloatBuffer buffer = BufferUtils.createFloatBuffer(vertices.length);
        buffer.put(vertices).flip();
        GL15.glBufferData(GL15.GL_ARRAY_BUFFER, buffer, GL15.GL_STATIC_DRAW);

        // Puntero 0: Posición (X,Y,Z). Salto de 5 floats.
        GL20.glVertexAttribPointer(0, 3, GL11.GL_FLOAT, false, 5 * Float.BYTES, 0);
        GL20.glEnableVertexAttribArray(0);

        // Puntero 1: Textura (U,V). Salto de 5 floats, empieza en el byte 12 (3 floats).
        GL20.glVertexAttribPointer(1, 2, GL11.GL_FLOAT, false, 5 * Float.BYTES, 3L * Float.BYTES);
        GL20.glEnableVertexAttribArray(1);

        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
        GL30.glBindVertexArray(0);
    }
// agregado para crear triangulos
    private void crearTrianguloBase() {
        // Vértices para un triángulo que apunta hacia la derecha (>)
        float[] vertices = {
            -0.5f,  0.5f, 0.0f,  // Arriba izquierda
            -0.5f, -0.5f, 0.0f,  // Abajo izquierda
             0.5f,  0.0f, 0.0f   // Punta derecha
        };

        vaoTriangulo = GL30.glGenVertexArrays();
        GL30.glBindVertexArray(vaoTriangulo);

        vboTriangulo = GL15.glGenBuffers();
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vboTriangulo);

        FloatBuffer buffer = BufferUtils.createFloatBuffer(vertices.length);
        buffer.put(vertices).flip();
        GL15.glBufferData(GL15.GL_ARRAY_BUFFER, buffer, GL15.GL_STATIC_DRAW);

        GL20.glVertexAttribPointer(0, 3, GL11.GL_FLOAT, false, 3 * Float.BYTES, 0);
        GL20.glEnableVertexAttribArray(0);

        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
        GL30.glBindVertexArray(0);
    }

    private void crearTrianguloMontanaBase() {
        // Vértices para un triángulo que apunta hacia arriba (^)
        float[] vertices = {
            -0.5f, -0.5f, 0.0f,  // Abajo izquierda
             0.5f, -0.5f, 0.0f,  // Abajo derecha
             0.0f,  0.5f, 0.0f   // Punta arriba
        };

        vaoMontana = GL30.glGenVertexArrays();
        GL30.glBindVertexArray(vaoMontana);

        vboMontana = GL15.glGenBuffers();
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vboMontana);

        FloatBuffer buffer = BufferUtils.createFloatBuffer(vertices.length);
        buffer.put(vertices).flip();
        GL15.glBufferData(GL15.GL_ARRAY_BUFFER, buffer, GL15.GL_STATIC_DRAW);

        GL20.glVertexAttribPointer(0, 3, GL11.GL_FLOAT, false, 3 * Float.BYTES, 0);
        GL20.glEnableVertexAttribArray(0);

        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
        GL30.glBindVertexArray(0);
    }

    /**
     * Reinicia estado de partida.
     * Se usa al iniciar app y al reiniciar tras game over.
     */
    private void resetGame() {
        // P1: Amarillo, salta con SPACE
        p1 = new Jugador(GLFW.GLFW_KEY_SPACE, GLFW.GLFW_KEY_SPACE, GLFW.GLFW_KEY_SPACE, 0.98f, 0.85f, 0.20f);
        // P2: Azul, salta con W o Flecha Arriba
        p2 = new Jugador(GLFW.GLFW_KEY_W, GLFW.GLFW_KEY_UP, GLFW.GLFW_KEY_UP, 0.20f, 0.60f, 0.98f);
        //P3: Rojo, salta con Q o A
        p3 = new Jugador(GLFW.GLFW_KEY_A, GLFW.GLFW_KEY_A, GLFW.GLFW_KEY_A, 0.98f, 0.00f, 0.00f);
        // --- AÑADIR ESTO ---
        velocidadTuberiasActual = VELOCIDAD_BASE;
        tiempoEntreTuberiasActual = TIEMPO_SPAWN_BASE;
        nivelActual = 1;
        // -------------------

        timerSpawn = 0.0f;
 
        timerSpawn = 0.0f;
        puntaje = 0;
        started = false;
        gameOver = false;
        tuberias.clear();
        actualizarTitulo();
    }

    /**
     * Input del jugador:
     * - ESC: salir.
     * - SPACE: empezar/saltar.
     * - R: reset manual (solo en game over).
     *
     * Se usa deteccion de flanco (prevSpace/prevR) para no disparar
     * multiples acciones mientras tecla permanece presionada.
     */
    private void procesarInput() {
        if (GLFW.glfwGetKey(window, GLFW.GLFW_KEY_ESCAPE) == GLFW.GLFW_PRESS) {
            GLFW.glfwSetWindowShouldClose(window, true);
        }

        // Input Jugador 1
        boolean saltoP1 = GLFW.glfwGetKey(window, p1.teclaSalto1) == GLFW.GLFW_PRESS;
        if (saltoP1 && !p1.prevSalto && !p1.muerto) {
            started = true;
            p1.velY = IMPULSO_SALTO;
            audio.reproducirSonidoSalto();
        }
        p1.prevSalto = saltoP1;

        // Input Jugador 2
        boolean saltoP2 = GLFW.glfwGetKey(window, p2.teclaSalto1) == GLFW.GLFW_PRESS ||
                          GLFW.glfwGetKey(window, p2.teclaSalto2) == GLFW.GLFW_PRESS;
        if (saltoP2 && !p2.prevSalto && !p2.muerto) {
            started = true;
            p2.velY = IMPULSO_SALTO;
            audio.reproducirSonidoSalto();
        }
        p2.prevSalto = saltoP2;

        // Input Jugador 3
        boolean saltoP3 = GLFW.glfwGetKey(window, p3.teclaSalto1) == GLFW.GLFW_PRESS ||
                          GLFW.glfwGetKey(window, p3.teclaSalto2) == GLFW.GLFW_PRESS;
        if (saltoP3 && !p3.prevSalto && !p3.muerto) {
            started = true;
            p3.velY = IMPULSO_SALTO;
            audio.reproducirSonidoSalto();
        }
        p3.prevSalto = saltoP3;


        // Reinicio global
        boolean rAhora = GLFW.glfwGetKey(window, GLFW.GLFW_KEY_R) == GLFW.GLFW_PRESS;
        if (rAhora && !prevR && gameOver) {
            resetGame();
        }
        prevR = rAhora;
    }

    /**
     * Actualizacion de logica por frame (dt en segundos):
     * - fisica vertical,
     * - spawn y movimiento de tuberias,
     * - puntaje y colisiones.
     */
   private void actualizar(float dt) {
        if (!started || gameOver) return;

        // --- MODIFICACIÓN: Pasamos la bandera de elevación automática a la física ---
        // Si el puntaje global llegó a 4, se activa la elevación automática hacia arriba
        boolean modoElevacion = (puntaje >= 1);

        actualizarFisica(p1, dt, modoElevacion);
        actualizarFisica(p2, dt, modoElevacion);
        actualizarFisica(p3, dt, modoElevacion);

        // El juego termina SOLO si TODOS mueren
        if (p1.muerto && p2.muerto && p3.muerto) {
            gameOver = true;
            actualizarTitulo();
            return;
        }
        
        // --- SISTEMA DE DIFICULTAD PROGRESIVA ---
        int maxPuntaje = 0;
        if (!p1.muerto) maxPuntaje = Math.max(maxPuntaje, p1.puntaje);
        if (!p2.muerto) maxPuntaje = Math.max(maxPuntaje, p2.puntaje);
        if (!p3.muerto) maxPuntaje = Math.max(maxPuntaje, p3.puntaje);
        if (maxPuntaje == 0) maxPuntaje = puntaje;
        
        nivelActual = 1 + (maxPuntaje / 1);

        velocidadTuberiasActual = VELOCIDAD_BASE + ((nivelActual - 1) * 0.08f);
        velocidadTuberiasActual = Math.min(velocidadTuberiasActual, VELOCIDAD_MAXIMA);

        tiempoEntreTuberiasActual = TIEMPO_SPAWN_BASE - ((nivelActual - 1) * 0.08f);
        tiempoEntreTuberiasActual = Math.max(tiempoEntreTuberiasActual, TIEMPO_SPAWN_MINIMO);
        // -----------------------------------------

        timerSpawn += dt;
        if (timerSpawn >= tiempoEntreTuberiasActual) {
            timerSpawn = 0.0f;
            spawnTuberia();
        }

        Iterator<Tuberia> it = tuberias.iterator();
        while (it.hasNext()) {
            Tuberia t = it.next();
            t.x -= velocidadTuberiasActual * dt;

            boolean anonatoAlguien = false;

            // Puntaje P1
            if (!p1.muerto && t.x + (TUBERIA_ANCHO * 0.5f) < BIRD_X && !t.puntuada[0]) {
                t.puntuada[0] = true; p1.puntaje++; 
                actualizarTitulo();
                anonatoAlguien = true;
            }
            // Puntaje P2
            if (!p2.muerto && t.x + (TUBERIA_ANCHO * 0.5f) < BIRD_X && !t.puntuada[1]) {
                t.puntuada[1] = true; p2.puntaje++; 
                actualizarTitulo();
                anonatoAlguien = true;
            }
             // Puntaje P3
            if (!p3.muerto && t.x + (TUBERIA_ANCHO * 0.5f) < BIRD_X && !t.puntuada[2]) {
                t.puntuada[2] = true; p3.puntaje++; 
                actualizarTitulo();
                anonatoAlguien = true;
            }

            if (anonatoAlguien) {
                int tempMax = 0;
                if (!p1.muerto) tempMax = Math.max(tempMax, p1.puntaje);
                if (!p2.muerto) tempMax = Math.max(tempMax, p2.puntaje);
                if (!p3.muerto) tempMax = Math.max(tempMax, p3.puntaje);
                puntaje = tempMax;
                
                actualizarTitulo();
                audio.reproducirSonidoPunto();
            }

            // Colisiones (Solo aplican si NO están en modo elevación para evitar morir al escapar hacia el espacio)
            if (!modoElevacion) {
                if (!p1.muerto && colisionaConTuberia(p1, t)) {
                    p1.muerto = true;
                    audio.reproducirSonidoGameOver();
                }
                if (!p2.muerto && colisionaConTuberia(p2, t)) {
                    p2.muerto = true;
                    audio.reproducirSonidoGameOver();
                }
                if (!p3.muerto && colisionaConTuberia(p3, t)) {
                    p3.muerto = true;
                    audio.reproducirSonidoGameOver();
                }
            }

            if (t.x + (TUBERIA_ANCHO * 0.5f) < -1.3f) {
                it.remove();
            }
        }
    }

   private void actualizarFisica(Jugador p, float dt, boolean modoElevacion) {
        // Expandimos el límite de cálculo vertical para que el juego procese el movimiento fuera de la pantalla
        if (p.y < -1.5f || p.y > 1.8f) return; 
        
        if (modoElevacion && !p.muerto) {
            // Si está vivo y pasamos el 4to tubo, se eleva constantemente hacia arriba
            p.velY = 1.2f; 
        } else {
            // Física normal de caída libre
            p.velY += GRAVEDAD * dt;
            if (p.velY < VELOCIDAD_MAX_CAIDA) p.velY = VELOCIDAD_MAX_CAIDA;
        }
        
        p.y += p.velY * dt;

        // --- SISTEMA DE DETECCIÓN DE MUERTE POR LÍMITES ---
        if (!p.muerto) {
            float birdTop = p.y + (BIRD_ALTO * 0.5f);
            float birdBottom = p.y - (BIRD_ALTO * 0.5f);
            
            // Si cae al suelo, muere inmediatamente
            if (birdBottom <= -1.0f) {
                p.muerto = true;
                audio.reproducirSonidoGameOver();
            }
            
            // Si está en modo elevación, muere SOLO cuando su parte inferior supera el techo de la pantalla (1.0f)
            // Si NO está en modo elevación, muere inmediatamente al tocar el techo normal (1.0f)
            if (modoElevacion) {
                float birdBottomSaliendo = p.y - (BIRD_ALTO * 0.5f);
                if (birdBottomSaliendo >= 1.0f) { // Ya no se ve absolutamente nada del pájaro
                    p.muerto = true;
                    audio.reproducirSonidoGameOver();
                }
            } else {
                if (birdTop >= 1.0f) {
                    p.muerto = true;
                    audio.reproducirSonidoGameOver();
                }
            }
        }
    }
    // Crea tuberia nueva en borde derecho con gap vertical aleatorio.
    private void spawnTuberia() {
        float gapCentro = GAP_MIN_CENTRO + random.nextFloat() * (GAP_MAX_CENTRO - GAP_MIN_CENTRO);
        tuberias.add(new Tuberia(1.2f, gapCentro));
    }

    /**
     * Colision AABB simplificada:
     * 1) Si no hay overlap horizontal, no colisiona.
     * 2) Si hay overlap horizontal, colisiona si el pajaro esta fuera del gap.
     */
    private boolean colisionaConTuberia(Jugador p, Tuberia t) {
        float birdLeft = BIRD_X - (BIRD_ANCHO * 0.5f);
        float birdRight = BIRD_X + (BIRD_ANCHO * 0.5f);
        float birdBottom = p.y - (BIRD_ALTO * 0.5f);
        float birdTop = p.y + (BIRD_ALTO * 0.5f);

        float pipeLeft = t.x - (TUBERIA_ANCHO * 0.5f);
        float pipeRight = t.x + (TUBERIA_ANCHO * 0.5f);
        
        if (!(birdRight > pipeLeft && birdLeft < pipeRight)) return false;

        float gapTop = t.gapCentroY + (GAP_ALTO * 0.5f);
        float gapBottom = t.gapCentroY - (GAP_ALTO * 0.5f);
        return birdTop > gapTop || birdBottom < gapBottom;
    }

    /**
     * Render del frame:
     * - fondo,
     * - tuberias,
     * - pajaro,
     * - franja central en game over.
     */
    private void render() {
        // Cielo (Mantenemos tu color base o lo hacemos un poco más vibrante)
        GL11.glClearColor(0.40f, 0.75f, 0.95f, 1.0f);
        GL11.glClear(GL11.GL_COLOR_BUFFER_BIT);

        // Activar pipeline y malla base
        GL20.glUseProgram(programa);
        GL30.glBindVertexArray(vao);

        float tiempoActual = (float) GLFW.glfwGetTime();

        // 1. Dibujar el fondo (Si hay Game Over, pasamos tiempo=0 para que se congele)
        dibujarEscenario(gameOver ? 0f : tiempoActual);

        // 2. Dibujar las tuberías
        for (Tuberia t : tuberias) {
            float gapTop = t.gapCentroY + (GAP_ALTO * 0.5f);
            float gapBottom = t.gapCentroY - (GAP_ALTO * 0.5f);

            // Tubo Superior
            float altoSuperior = 1.0f - gapTop;
            if (altoSuperior > 0.0f) {
                float yCentroSup = gapTop + (altoSuperior * 0.5f);
                // Cuerpo del tubo
                dibujarRect(t.x, yCentroSup, TUBERIA_ANCHO, altoSuperior, 0.18f, 0.70f, 0.25f);
                // Borde/Tapa del tubo (Un poco más ancho y oscuro)
                dibujarRect(t.x, gapTop + 0.05f, TUBERIA_ANCHO + 0.02f, 0.1f, 0.1f, 0.5f, 0.1f);
            }

            // Tubo Inferior
            float altoInferior = gapBottom + 1.0f;
            if (altoInferior > 0.0f) {
                float yCentroInf = -1.0f + (altoInferior * 0.5f);
                dibujarRect(t.x, yCentroInf, TUBERIA_ANCHO, altoInferior, 0.18f, 0.70f, 0.25f);
                dibujarRect(t.x, gapBottom - 0.05f, TUBERIA_ANCHO + 0.02f, 0.1f, 0.1f, 0.5f, 0.1f);
            }
        }

        // 3. Dibujar a los jugadores (Llamadas a tus métodos dibujarPajaro)
        dibujarPajaro(p1);
        dibujarPajaro(p2);
        dibujarPajaro(p3);
        // 4. Mejoras de UI / Pantallas
        if (!started) {
            // Pantalla de inicio antes de empezar a jugar.
            dibujarTextura(texEmpezar, 0.0f, 0.08f, 1.6f, 0.16f);
            dibujarTextura(texInstrucciones, 0.0f, -0.12f, 1.4f, 0.12f);
        } else if (gameOver) {
            dibujarTextura(texGameOver, 0.0f, 0.1f, 1.2f, 0.25f);
        }


        // Dibuja el puntaje del jugador (puedes duplicarlo si usas multijugador)
        dibujarScore(puntaje, -0.9f, 0.85f);
    }

    // Helper de dibujo parametrico de rectangulos.
    private void dibujarRect(float x, float y, float ancho, float alto, float r, float g, float b) {
        // Traslacion del quad.
        GL20.glUniform2f(uOffsetLocation, x, y);
        // Escala del quad.
        GL20.glUniform2f(uScaleLocation, ancho, alto);
        // Color.
        GL20.glUniform3f(uColorLocation, r, g, b);
        // Dibujar 2 triangulos.
        GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, 6);
    }

    private void dibujarTriangulo(float x, float y, float ancho, float alto, float r, float g, float b) {
        GL20.glUniform2f(uOffsetLocation, x, y);
        GL20.glUniform2f(uScaleLocation, ancho, alto);
        GL20.glUniform3f(uColorLocation, r, g, b);
        GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, 3);
    }

    private void dibujarPajaro(Jugador p) {
        // Si el pájaro cayó muy abajo de la pantalla, no gastamos recursos dibujándolo
        if (p.y < -1.2f) return;

        // --- 1. FIGURAS TRIANGULARES (Capa trasera) ---
        GL30.glBindVertexArray(vaoTriangulo);

        // Pico (Naranja)
        dibujarTriangulo(BIRD_X + 0.05f, p.y - 0.01f, 0.04f, 0.03f, 1.0f, 0.5f, 0.0f);

        // Cola (Tono más oscuro basado en el color del jugador)
        dibujarTriangulo(BIRD_X - 0.05f, p.y, -0.04f, 0.04f, p.r * 0.7f, p.g * 0.7f, p.b * 0.7f);

        // --- 2. FIGURAS RECTANGULARES (Capa frontal) ---
        GL30.glBindVertexArray(vao);

        // Cuerpo principal usando el color del jugador actual
        dibujarRect(BIRD_X, p.y, BIRD_ANCHO, BIRD_ALTO, p.r, p.g, p.b);

        // Ojo
        dibujarRect(BIRD_X + 0.02f, p.y + 0.02f, 0.03f, 0.03f, 1.0f, 1.0f, 1.0f);
        
        // Pupila (Si está muerto, podemos hacer la pupila gris o roja, aquí la dejamos negra)
        dibujarRect(BIRD_X + 0.025f, p.y + 0.02f, 0.01f, 0.01f, 0.0f, 0.0f, 0.0f);

        // --- 3. ALA ANIMADA ---
        // Si está muerto el ala se queda quieta
        float offsetAlaY = 0.0f;
        if (!p.muerto) {
            float tiempo = (float) GLFW.glfwGetTime();
            float velocidadAleteo = (p.velY > 0) ? 25.0f : 8.0f;
            offsetAlaY = (float) Math.sin(tiempo * velocidadAleteo) * 0.015f;
        }
        dibujarRect(BIRD_X - 0.01f, p.y - 0.01f + offsetAlaY, 0.05f, 0.03f, 0.95f, 0.95f, 0.95f);
    }

    private void dibujarEscenario(float tiempo) {
        // --- SOL ---
        // Cuadrado amarillo brillante en la esquina superior
        dibujarRect(0.6f, 0.6f, 0.2f, 0.2f, 1.0f, 0.9f, 0.2f);

        // --- MONTAÑAS (Efecto Parallax Lento) ---
        // El módulo (%) hace que el valor vuelva a 0 creando un bucle infinito
        float parallaxLento = (tiempo * 0.1f) % 1.5f;

        // Montañas apuntan hacia arriba y usan un VAO dedicado.
        GL30.glBindVertexArray(vaoMontana);
        // Dibujamos montañas en grupos con espacios entre algunos picos.
        // Hay montañas juntas y otras separadas para recrear el estilo anterior.
        for (int i = 0; i < 3; i++) {
            float offset = i * 1.5f;
            // Grupo de dos picos cercanos
            dibujarTriangulo(-1.0f - parallaxLento + offset, -0.75f, 0.75f, 1.0f, 0.18f, 0.42f, 0.22f);
            dibujarTriangulo(-0.45f - parallaxLento + offset, -0.75f, 0.55f, 0.85f, 0.24f, 0.55f, 0.30f);
            // Espacio antes del siguiente conjunto de montañas
            dibujarTriangulo(0.25f - parallaxLento + offset, -0.75f, 0.65f, 0.95f, 0.22f, 0.48f, 0.27f);
            dibujarTriangulo(0.85f - parallaxLento + offset, -0.75f, 0.50f, 0.75f, 0.28f, 0.60f, 0.33f);
        }
        // Restauramos el VAO principal después de dibujar las montañas.
        GL30.glBindVertexArray(vao);

        // --- SUELO (Efecto Parallax Rápido) ---
        // El suelo se mueve más rápido que las montañas para dar profundidad
        float parallaxSuelo = (tiempo * 0.6f) % 0.2f;

        // Base de tierra (Marrón)
        dibujarRect(0.0f, -0.9f, 2.0f, 0.2f, 0.6f, 0.4f, 0.2f); 
        // Capa de césped (Verde oscuro)
        dibujarRect(0.0f, -0.8f, 2.0f, 0.05f, 0.15f, 0.5f, 0.15f); 

        // Rayas en el césped para que el movimiento sea evidente a los ojos
        for(int i = -10; i < 12; i++) {
            dibujarRect((i * 0.2f) - parallaxSuelo, -0.8f, 0.02f, 0.05f, 0.1f, 0.4f, 0.1f);
        }
    }

    private void dibujarTextura(int texturaId, float x, float y, float ancho, float alto) {
        GL20.glUniform2f(uOffsetLocation, x, y);
        GL20.glUniform2f(uScaleLocation, ancho, alto);
        GL20.glUniform3f(uColorLocation, 1.0f, 1.0f, 1.0f); // Tinte blanco neutro

        GL20.glUniform1i(uUsarTexturaLocation, 1); // Encendemos el modo textura
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texturaId);

        GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, 6);

        GL11.glBindTexture(GL11.GL_TEXTURE_2D, 0);
        GL20.glUniform1i(uUsarTexturaLocation, 0); // Apagamos para no romper tus dibujos sólidos
    }

    private void dibujarScore(int score, float startX, float startY) {
        String s = String.valueOf(score);
        float charWidth = 0.08f; 
        for (int i = 0; i < s.length(); i++) {
            int digito = s.charAt(i) - '0';
            dibujarTextura(texNumeros[digito], startX + (i * charWidth), startY, charWidth, 0.12f);
        }
    }

    // Actualiza feedback visual en barra de titulo.
    private void actualizarTitulo() {
        // Añadimos la variable "nivelActual" al formato del título
        String tituloBase = String.format("Nivel: %d | P1 (Amarillo): %d | P2 (Azul): %d | P3 (Rojo): %d", nivelActual, p1.puntaje, p2.puntaje, p3.puntaje);
        
        if (!started) {
            GLFW.glfwSetWindowTitle(window, tituloBase + " | SPACE/W/Q para empezar");
        } else if (gameOver) {
            GLFW.glfwSetWindowTitle(window, tituloBase + " | GAME OVER - R para reiniciar");
        } else {
            GLFW.glfwSetWindowTitle(window, tituloBase);
        }
    }

    /**
     * Bucle principal:
     * - calcula dt,
     * - procesa input,
     * - actualiza logica,
     * - renderiza,
     * - swap/poll.
     */
    private void loop() {
        float ultimoTiempo = (float) GLFW.glfwGetTime();
        while (!GLFW.glfwWindowShouldClose(window)) {
            float ahora = (float) GLFW.glfwGetTime();
            float dt = ahora - ultimoTiempo;
            ultimoTiempo = ahora;
            // Limite de dt para evitar "saltos" grandes si el frame se congela.
            if (dt > 0.033f) {
                dt = 0.033f;
            }

            procesarInput();
            actualizar(dt);
            render();

            // Presentar frame y leer eventos.
            GLFW.glfwSwapBuffers(window);
            GLFW.glfwPollEvents();
        }
    }

    // Liberacion de recursos.
    private void cleanup() {
        // Detener audio
        if (audio != null) {
            audio.detener();
        }
        
        GL30.glDeleteVertexArrays(vao);
        GL15.glDeleteBuffers(vbo);
        GL30.glDeleteVertexArrays(vaoTriangulo);
        GL15.glDeleteBuffers(vboTriangulo);
        GL30.glDeleteVertexArrays(vaoMontana);
        GL15.glDeleteBuffers(vboMontana);
        GL20.glDeleteProgram(programa);
        GLFW.glfwDestroyWindow(window);
        GLFW.glfwTerminate();
    }

    // Entry point.
    public static void main(String[] args) {
        new AppFlappyBird().run();
    }
}
