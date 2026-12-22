package it.epstein.glyphnotify

/**
 * Selezione deterministica della regola da applicare a una notifica.
 *
 * Quando più regole combaciano, vince la più specifica:
 * 1. keyword più lunga (longest match wins);
 * 2. a parità di keyword, package più lungo/specifico;
 * 3. a parità totale, la prima regola in ordine di definizione.
 *
 * Esempio: con keyword "WAL_" (zona A) e "WAL_Irene" (zona B), il titolo
 * "WAL_Irene: ..." accende la zona B senza che l'utente configuri ordini o esclusioni.
 */
object RuleMatcher {

    fun select(rules: List<Rule>, pkg: String, title: String, text: String): Rule? =
        rules.withIndex()
            .filter { it.value.matches(pkg, title, text) }
            .maxWithOrNull(
                compareBy<IndexedValue<Rule>> { it.value.keyword.length }
                    .thenBy { it.value.pkg.length }
                    .thenBy { -it.index }
            )
            ?.value

    /**
     * Frame corrente = unione delle zone delle notifiche attive.
     * Insieme vuoto => frame a zero (tutte le zone spente).
     */
    fun frameFor(zones: Collection<Int>): IntArray {
        val frame = IntArray(5)
        for (z in zones) {
            if (z in 0..4) frame[z] = 4095
        }
        return frame
    }
}
