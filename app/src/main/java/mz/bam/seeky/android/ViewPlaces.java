package mz.bam.seeky.android;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * 5.88 · A exibição (lista, grelha, tamanho…) guarda-se por lugar: o Início, cada categoria da Pesquisa, os Favoritos
 * e cada pasta têm a sua. Um lugar sem escolha própria usa a geral («view_mode» e «icon_size»).
 */
final class ViewPlaces {
    static final int MODES = 6;
    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("view_places", 0); }
    /** {modo, tamanho} do primeiro lugar da lista que tenha escolha própria; senão, a geral. */
    static int[] get(Context c, String... places) {
        for (String place : places) { int v = prefs(c).getInt(place, -1); if (v >= 0) return new int[]{mode(v / 10), IconSizing.bounded(v % 10)}; }
        return new int[]{mode(c.getSharedPreferences("seeky", 0).getInt("view_mode", 3)), IconSizing.icons(c)};
    }
    static void set(Context c, String place, int mode, int size) { prefs(c).edit().putInt(place, mode(mode) * 10 + IconSizing.bounded(size)).apply(); }
    /** A mesma exibição em todo o lado: passa a ser a geral e as escolhas de cada lugar saem. */
    static void everywhere(Context c, int mode, int size) {
        c.getSharedPreferences("seeky", 0).edit().putInt("view_mode", mode(mode)).putInt("icon_size", IconSizing.bounded(size)).apply();
        prefs(c).edit().clear().apply();
    }
    static int mode(int m) { return Math.max(0, Math.min(MODES - 1, m)); }
    private ViewPlaces() {}
}
