package net.donila.friend.entity;

import net.minecraft.nbt.CompoundTag;

/**
 * Barra de rencor de Borya (versión no oficial en español).
 * Tres niveles. Se guarda en el mundo (NBT) y baja sola con el tiempo del mundo.
 * Todos los números que se pueden cambiar están aquí arriba.
 */
public final class Rencor {
    /** Un día de Minecraft, en ticks. */
    public static final long DIA = 24000L;

    // ---- Tipos de ofensa ----
    public static final int GOLPE = 0;
    public static final int BOTIN = 1;
    public static final int HORNO = 2;
    public static final int AGUA = 3;
    public static final int PARED = 4;

    /** Puntos que suma cada ofensa. */
    private static final int[] PUNTOS = {5, 10, 10, 15, 25};
    /** Ventana (ticks) en la que una misma ofensa no se cuenta dos veces. */
    private static final long[] VENTANA = {40L, 1200L, 1200L, 1200L, 1200L};

    /** Puntos necesarios para cada nivel (índice 0 no se usa). */
    private static final int[] UMBRAL = {0, 8, 40, 100};
    /** Días de Minecraft que dura cada nivel. El 3 son 40 días sin hacer nada (20 con perdón y buen trato diarios). */
    private static final int[] DIAS = {0, 3, 6, 40};
    private static final int TOPE_PUNTOS = 140;
    /** Con los puros golpes no se pasa de aquí (queda en nivel 2). */
    private static final int TOPE_GOLPES = 60;

    private int nivel;
    private int puntos;
    private long hasta;
    private long diaBueno = -1L;
    private long reducidoHoy;
    private long diaPerdon = -1L;
    private final long[] ultima = new long[PUNTOS.length];

    public Rencor() {
        java.util.Arrays.fill(this.ultima, Long.MIN_VALUE / 2);
    }

    public int nivel() {
        return this.nivel;
    }

    public int puntos() {
        return this.puntos;
    }

    /** Ticks que faltan para que baje el nivel actual. */
    public long restante(long ahora) {
        return this.nivel > 0 ? Math.max(0L, this.hasta - ahora) : 0L;
    }

    /** Cuánto falta, de 0.0 (nada) a 1.0 (recién enojado), para dibujar la barra. */
    public float fraccion(long ahora) {
        if (this.nivel <= 0) {
            return 0.0F;
        }
        return Math.min(1.0F, this.restante(ahora) / (float) (DIAS[this.nivel] * DIA));
    }

    /** Registra una ofensa. Devuelve true si por ella Borya subió de nivel. */
    public boolean ofensa(int tipo, long ahora) {
        if (tipo < 0 || tipo >= PUNTOS.length) {
            return false;
        }
        if (ahora - this.ultima[tipo] < VENTANA[tipo]) {
            return false;
        }
        // Los golpes solos no llevan al odio absoluto: para el nivel 3 hacen falta cosas graves.
        if (tipo == GOLPE && this.puntos >= TOPE_GOLPES) {
            return false;
        }
        this.ultima[tipo] = ahora;
        this.puntos = Math.min(TOPE_PUNTOS, this.puntos + PUNTOS[tipo]);
        int objetivo = 0;
        for (int n = 3; n >= 1; n--) {
            if (this.puntos >= UMBRAL[n]) {
                objetivo = n;
                break;
            }
        }
        boolean sube = objetivo > this.nivel;
        if (sube) {
            this.nivel = objetivo;
        }
        if (this.nivel > 0) {
            this.hasta = ahora + DIAS[this.nivel] * DIA;
        }
        return sube;
    }

    /** Avanza el tiempo. Devuelve cuántos niveles bajó Borya en este momento. */
    public int tick(long ahora) {
        int bajo = 0;
        while (this.nivel > 0 && ahora >= this.hasta) {
            this.nivel--;
            bajo++;
            if (this.nivel > 0) {
                this.puntos = UMBRAL[this.nivel];
                this.hasta = ahora + DIAS[this.nivel] * DIA;
            } else {
                this.puntos = 0;
                this.hasta = 0L;
            }
        }
        return bajo;
    }

    /** Buen trato (comida, regalos, etc.): acorta el enojo, hasta 1 día extra por cada día de Minecraft. */
    public void buenTrato(long ahora, long ticks) {
        if (this.nivel <= 0) {
            return;
        }
        long dia = ahora / DIA;
        if (dia != this.diaBueno) {
            this.diaBueno = dia;
            this.reducidoHoy = 0L;
        }
        long r = Math.min(ticks, DIA - this.reducidoHoy);
        if (r <= 0L) {
            return;
        }
        this.reducidoHoy += r;
        this.hasta -= r;
    }

    /** Pedir perdón: una vez por día de Minecraft. Devuelve true si Borya lo aceptó. */
    public boolean perdon(long ahora) {
        if (this.nivel <= 0) {
            return false;
        }
        long dia = ahora / DIA;
        if (dia == this.diaPerdon) {
            return false;
        }
        this.diaPerdon = dia;
        this.buenTrato(ahora, DIA);
        return true;
    }

    public void guardar(CompoundTag tag) {
        tag.putInt("RencorNivel", this.nivel);
        tag.putInt("RencorPuntos", this.puntos);
        tag.putLong("RencorHasta", this.hasta);
        tag.putLong("RencorDiaBueno", this.diaBueno);
        tag.putLong("RencorReducido", this.reducidoHoy);
        tag.putLong("RencorDiaPerdon", this.diaPerdon);
    }

    public void cargar(CompoundTag tag) {
        this.nivel = Math.max(0, Math.min(3, tag.getInt("RencorNivel")));
        this.puntos = Math.max(0, Math.min(TOPE_PUNTOS, tag.getInt("RencorPuntos")));
        this.hasta = tag.getLong("RencorHasta");
        this.diaBueno = tag.contains("RencorDiaBueno") ? tag.getLong("RencorDiaBueno") : -1L;
        this.reducidoHoy = tag.getLong("RencorReducido");
        this.diaPerdon = tag.contains("RencorDiaPerdon") ? tag.getLong("RencorDiaPerdon") : -1L;
        if (this.nivel == 0) {
            this.puntos = 0;
            this.hasta = 0L;
        }
    }
}
