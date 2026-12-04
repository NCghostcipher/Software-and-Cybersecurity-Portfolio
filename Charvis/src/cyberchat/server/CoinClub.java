package cyberchat.server;
import com.google.gson.*;
import java.sql.Connection;
import java.time.LocalDate;
import java.security.SecureRandom;
import static cyberchat.common.Json.*;
import static cyberchat.server.Database.*;
final class CoinClub {
    private static final SecureRandom RANDOM=new SecureRandom();
    private CoinClub() {
    }
    private static long now() {
        return System.currentTimeMillis();
    }
    static JsonObject gate(Connection c, String uid) throws Exception {
        JsonObject g=one(c, "SELECT eligible_day,verified,locked FROM age_gates WHERE user_id=?", uid);
        boolean eligible=g.has("eligible_day")&&l(g, "eligible_day")>=0&&l(g, "eligible_day")<=Streaks.day(now());
        return obj("declared", g.has("eligible_day")&&l(g, "eligible_day")>=0, "eligible", eligible, "locked", l(g, "locked")==1, "allowed", eligible&&l(g, "verified")==1&&l(g, "locked")==0);
    }
    static JsonObject access(Connection c,String uid,boolean strict) throws Exception {
        JsonObject g=gate(c,uid);g.addProperty("strict",strict);
        if(!strict)g.addProperty("allowed",!b(g,"locked")&&(!b(g,"declared")||b(g,"eligible")));
        return g;
    }
    static void requireAdult(Connection c, String uid,boolean strict) throws Exception {
        if (!b(access(c, uid,strict), "allowed"))throw new IllegalArgumentException("Area riservata ad account maggiorenni verificati e abilitati");
    }
    static JsonObject declare(Connection c, String uid, JsonObject p) throws Exception {
        LocalDate dob;
        try{
            dob=LocalDate.parse(require(p, "birth", 10));
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("Inserisci una data di nascita valida");
        }
        LocalDate today=LocalDate.ofEpochDay(Streaks.day(now()));
        if (dob.isAfter(today)||dob.isBefore(today.minusYears(120)))throw new IllegalArgumentException("Data di nascita non valida");
        long eligible=dob.plusYears(18).isAfter(today)?dob.plusYears(18).toEpochDay():0;
        exec(c, "INSERT INTO age_gates(user_id,eligible_day) VALUES(?,?) ON CONFLICT(user_id) DO UPDATE SET eligible_day=excluded.eligible_day WHERE age_gates.eligible_day<0", uid, eligible);
        return gate(c, uid);
    }
    static void adjustAge(Connection c, String uid, String action) throws Exception {
        exec(c, "INSERT INTO age_gates(user_id,eligible_day) VALUES(?,-1) ON CONFLICT DO NOTHING", uid);
        switch (action) {
            case "verify" -> {
                if (!b(gate(c, uid), "eligible"))throw new IllegalArgumentException("Serve una dichiarazione compatibile con la maggiore età");
                exec(c, "UPDATE age_gates SET verified=1 WHERE user_id=?", uid);
            }
            case "revoke" -> exec(c, "UPDATE age_gates SET verified=0 WHERE user_id=?", uid);
            case "lock", "unlock" -> exec(c, "UPDATE age_gates SET locked=? WHERE user_id=?", action.equals("lock")?1:0, uid);
            default -> throw new IllegalArgumentException("Usa verify, revoke, lock oppure unlock");
        }
        if (action.equals("lock")||action.equals("revoke"))cancelOpen(c, uid);
    }
    static void cancelOpen(Connection c, String uid) throws Exception {
        exec(c, "UPDATE coin_tables SET state='cancelled' WHERE (host=? OR guest=?) AND state IN ('invited','ready')", uid, uid);
    }
    private static void wallet(Connection c, String uid) throws Exception {
        if (exec(c, "INSERT INTO coin_wallets(user_id,balance) VALUES(?,100) ON CONFLICT DO NOTHING", uid)==1)
        exec(c, "INSERT INTO coin_ledger(user_id,reference,action,delta,created) VALUES(?,'welcome','grant',100,?)", uid, now());
    }
    private static void move(Connection c, String uid, String ref, String action, int delta) throws Exception {
        if (exec(c, "UPDATE coin_wallets SET balance=balance+? WHERE user_id=? AND balance+?>=0", delta, uid, delta)!=1)throw new IllegalArgumentException("Saldo monete insufficiente");
        exec(c, "INSERT INTO coin_ledger(user_id,reference,action,delta,created) VALUES(?,?,?,?,?)", uid, ref, action, delta, now());
    }
    static JsonObject handle(Connection c, String uid, String op, JsonObject p, boolean strict) throws Exception {
        if (op.equals("AGE_VIEW"))return access(c, uid,strict);
        if (op.equals("AGE_DECLARE"))return declare(c, uid, p);
        requireAdult(c, uid,strict);
        if (!op.equals("COIN_INFO"))wallet(c, uid);
        if (op.equals("COIN_HOME"))return obj("balance", l(one(c, "SELECT balance FROM coin_wallets WHERE user_id=?", uid), "balance"),
        "tables", query(c, "SELECT * FROM coin_tables WHERE host=? OR guest=? ORDER BY created DESC LIMIT 30", uid, uid),
        "ledger", query(c, "SELECT action,delta,created FROM coin_ledger WHERE user_id=? ORDER BY created DESC LIMIT 20", uid));
        if (op.equals("COIN_CREATE")) {
            String nonce=require(p, "nonce", 64), side=require(p, "side", 8), guest=s(p, "guest");
            JsonObject old=one(c, "SELECT * FROM coin_tables WHERE host=? AND nonce=?", uid, nonce);
            if (!old.isEmpty())return old;
            int stake=Math.toIntExact(l(p, "stake"));
            if (stake<1||stake>25||!(side.equals("testa")||side.equals("croce")))throw new IllegalArgumentException("Scegli testa o croce e da 1 a 25 monete");
            if (l(one(c, "SELECT balance FROM coin_wallets WHERE user_id=?", uid), "balance")<stake)throw new IllegalArgumentException("Saldo insufficiente");
            if (!guest.isEmpty()) {
                requireAccepted(c, uid, guest);
                requireAdult(c, guest,strict);
            }
            String t=id();
            exec(c, "INSERT INTO coin_tables(id,host,guest,stake,side,state,created,nonce) VALUES(?,?,?,?,?,?,?,?)", t, uid, guest.isEmpty()?null:guest, stake, side, guest.isEmpty()?"ready":"invited", now(), nonce);
            return one(c, "SELECT * FROM coin_tables WHERE id=?", t);
        }
        String t=require(p, "table", 64);
        JsonObject row=one(c, "SELECT * FROM coin_tables WHERE id=? AND (host=? OR guest=?)", t, uid, uid);
        if (row.isEmpty())throw new IllegalArgumentException("Tavolo non disponibile");
        String host=s(row, "host"), guest=s(row, "guest"), state=s(row, "state");
        if (!guest.isEmpty()) {
            requireAccepted(c, host, guest);
            requireAdult(c, host,strict);
            requireAdult(c, guest,strict);
        }
        switch (op) {
            case "COIN_INFO" -> {
                row.add("chat", query(c, "SELECT * FROM (SELECT m.id,m.body,u.name,m.created FROM table_chat m JOIN users u ON u.id=m.author WHERE table_id=? ORDER BY m.created DESC,m.id DESC LIMIT 60) r ORDER BY created,id", t));
                return row;
            }
            case "COIN_ACCEPT" -> {
                if (!guest.equals(uid)||!state.equals("invited"))throw new IllegalArgumentException("Invito non disponibile");
                exec(c, "UPDATE coin_tables SET state='ready' WHERE id=? AND state='invited'", t);
            }
            case "COIN_CANCEL" -> {
                if (!state.equals("invited")&&!state.equals("ready"))throw new IllegalArgumentException("Tavolo già concluso");
                exec(c, "UPDATE coin_tables SET state='cancelled' WHERE id=?", t);
            }
            case "COIN_CHAT" -> {
                if (!state.equals("ready")&&!state.equals("done"))throw new IllegalArgumentException("Accettate prima l’invito");
                exec(c, "INSERT INTO table_chat(id,table_id,author,body,created,nonce) VALUES(?,?,?,?,?,?) ON CONFLICT(table_id,author,nonce) DO NOTHING", id(), t, uid, require(p, "text", 500), now(), require(p, "nonce", 64));
            }
            case "COIN_FLIP" -> {
                if (!uid.equals(host))throw new IllegalArgumentException("Il lancio spetta a chi ha aperto il tavolo");
                if (state.equals("done"))return row;
                if (!state.equals("ready")||exec(c, "UPDATE coin_tables SET state='rolling' WHERE id=? AND state='ready'", t)!=1)throw new IllegalArgumentException("Attendi l’accettazione dell’invito");
                int stake=(int)l(row, "stake");
                move(c, host, t, "stake", -stake);
                if (!guest.isEmpty()) {
                    wallet(c, guest);
                    move(c, guest, t, "stake", -stake);
                }
                String result=RANDOM.nextBoolean()?"testa":"croce";
                String winner=result.equals(s(row, "side"))?host:guest;
                if (!winner.isEmpty())move(c, winner, t, "win", 2*stake);
                exec(c, "UPDATE coin_tables SET state='done',result=?,winner=? WHERE id=?", result, winner, t);
            }
            default -> throw new IllegalArgumentException("Operazione tavolo sconosciuta");
        }
        return one(c, "SELECT * FROM coin_tables WHERE id=?", t);
    }
}
