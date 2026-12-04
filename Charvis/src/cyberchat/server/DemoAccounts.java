package cyberchat.server;

import com.google.gson.JsonObject;
import java.sql.Connection;
import java.util.List;
import static cyberchat.common.Json.*;

/** Explicit, host-only creation of sample accounts; NEVER enabled automatically. */
public final class DemoAccounts {
    private DemoAccounts() {}
    public static final String PASSWORD=demoPassword();
    private static String demoPassword(){
        String configured=System.getenv("CHARVIS_DEMO_PASSWORD");
        if(configured!=null && configured.length()>=10 && configured.matches("(?s).*[A-Z].*") && configured.matches("(?s).*[^a-zA-Z0-9].*")) return configured;
        return "Aa!"+java.util.UUID.randomUUID();
    }
    public static final List<String> USERS=List.of("prova_alice","prova_bruno","prova_clara");
    public static final String CREDENTIALS="Account di prova (solo LAN privata):\n\n"+
        "prova_alice / "+PASSWORD+"\n"+
        "prova_bruno / "+PASSWORD+"\n"+
        "prova_clara / "+PASSWORD+"\n\n"+
        "Non utilizzare queste credenziali in una rete pubblica.\n"+
        "Apri due client Charvis e accedi con due account diversi.\n"+
        "Gli account demo sono già amici tra loro: con due client puoi sfidarli subito.\n"+
        "Per giocare con il tuo account principale, invia una richiesta di amicizia.";

    public static synchronized int create(Database database) throws Exception {
        try(Connection c=database.connection()) {
            if(Database.one(c,"SELECT id FROM users WHERE username NOT IN (?,?,?) LIMIT 1",
                    USERS.get(0),USERS.get(1),USERS.get(2)).isEmpty())
                throw new IllegalArgumentException("Crea prima il tuo account personale in Charvis; poi torna qui per aggiungere gli account di prova.");
        }
        int created=0;
        for(String user:USERS){
            try(Connection c=database.connection()){
                if(!Database.one(c,"SELECT id FROM users WHERE username=?",user).isEmpty())continue;
            }
            JsonObject r=database.register(obj("username",user,"name",switch(user){
                case "prova_alice"->"Alice (demo)";
                case "prova_bruno"->"Bruno (demo)";
                default->"Clara (demo)";
            },"password",PASSWORD));
            try(Connection c=database.connection()){
                Database.exec(c,"UPDATE users SET admin=0,bio=? WHERE id=?",
                    switch(user){case "prova_alice"->"Account di prova · scacchi, scopa e messaggi";
                        case "prova_bruno"->"Account di prova · briscola, blackjack e roulette";
                        default->"Account di prova · social e chat";},s(r,"id"));
            }
            created++;
        }
        // Users explicitly generated in demo mode can play online together without additional friend requests.
        try(Connection c=database.connection()){
            for(String own:USERS)for(String peer:USERS)if(!own.equals(peer)){
                JsonObject first=Database.one(c,"SELECT id FROM users WHERE username=?",own);
                JsonObject second=Database.one(c,"SELECT id FROM users WHERE username=?",peer);
                if(!first.isEmpty()&&!second.isEmpty())Database.exec(c,
                    "INSERT INTO relations(owner,other,state) VALUES(?,?,'accepted') ON CONFLICT(owner,other) DO NOTHING",
                    s(first,"id"),s(second,"id"));
            }
        }
        return created;
    }
}
