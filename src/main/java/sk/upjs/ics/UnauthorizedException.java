package sk.upjs.ics;

/**
 * Vynimka pri neuspesnom prihlaseni alebo chýbajucom opravneni.
 */
public class UnauthorizedException extends Exception {

    public UnauthorizedException(String message) {
        super(message);
    }
}
