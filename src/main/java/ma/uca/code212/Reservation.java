package ma.uca.code212;

import java.time.LocalDateTime;
import java.util.Objects;

public record Reservation(long id, String materiel, String demandeur,
                          LocalDateTime debut, LocalDateTime fin) {
    public Reservation {
        Objects.requireNonNull(debut, "Début obligatoire");
        Objects.requireNonNull(fin, "Fin obligatoire");
        if (demandeur == null || demandeur.isBlank()) {
            throw new IllegalArgumentException("Demandeur obligatoire");
        }
        if (!debut.isBefore(fin)) {
            throw new IllegalArgumentException("Le début doit précéder la fin");
        }
    }

    public boolean chevauche(Reservation autre) {
        return materiel.equals(autre.materiel())
            && debut.isBefore(autre.fin())
            && autre.debut().isBefore(fin);
    }
}
