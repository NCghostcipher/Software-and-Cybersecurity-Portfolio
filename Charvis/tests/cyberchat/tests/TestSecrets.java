package cyberchat.tests;
public final class TestSecrets {
 private TestSecrets() {}
 public static final String PRIMARY = generate(), BACKUP = generate(), WRONG = generate();
 private static String generate(){return "Aa!"+java.util.UUID.randomUUID();}
}
