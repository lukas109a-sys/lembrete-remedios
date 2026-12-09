package com.lukas.lembreteremedios;

import java.util.Locale;

/** Converte um horário para português falado, como o Lukas pediu. */
public class HoraPorExtenso {

    public static String falar(int hora, int minuto) {
        if (hora == 0 && minuto == 0) return "meia-noite";
        if (hora == 12 && minuto == 0) return "meio-dia";
        if (hora == 12 && minuto == 30) return "meio-dia e meia";

        String periodo;
        int hora12 = hora;
        if (hora == 0) {
            hora12 = 12;
            periodo = "da madrugada";
        } else if (hora < 6) {
            periodo = "da madrugada";
        } else if (hora < 12) {
            periodo = "da manhã";
        } else if (hora == 12) {
            periodo = "da tarde";
        } else if (hora < 18) {
            hora12 = hora - 12;
            periodo = "da tarde";
        } else if (hora < 24) {
            hora12 = hora - 12;
            periodo = "da noite";
        } else {
            periodo = "";
        }

        String horaTexto = numeroPorExtenso(hora12);
        if (minuto == 0) {
            return horaTexto + " " + periodo;
        }
        if (minuto == 30) {
            return horaTexto + " e meia " + periodo;
        }
        return horaTexto + " e " + numeroPorExtenso(minuto) + " " + periodo;
    }

    public static String numeroPorExtenso(int n) {
        String[] unidades = {"zero", "uma", "duas", "três", "quatro", "cinco",
                "seis", "sete", "oito", "nove", "dez", "onze", "doze",
                "treze", "quatorze", "quinze", "dezesseis", "dezessete",
                "dezoito", "dezenove", "vinte"};
        String[] dezenas = {"", "", "vinte", "trinta", "quarenta", "cinquenta"};
        if (n <= 20) return unidades[n];
        if (n < 60) {
            int d = n / 10;
            int u = n % 10;
            if (u == 0) return dezenas[d];
            return dezenas[d] + " e " + unidades[u];
        }
        return String.valueOf(n);
    }

    /** Exemplos verificados: 09:30 -> "nove e meia da manhã",
     *  14:20 -> "duas e vinte da tarde", 20:40 -> "oito e quarenta da noite". */
    public static String falar(String hhmm) {
        try {
            String[] p = hhmm.split(":");
            return falar(Integer.parseInt(p[0]), Integer.parseInt(p[1]));
        } catch (Exception e) {
            return hhmm;
        }
    }
}
