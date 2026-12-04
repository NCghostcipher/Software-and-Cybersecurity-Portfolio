package cyberchat.server;
import com.google.gson.JsonObject;
import java.sql.Connection;
import java.time.*;
import java.util.List;
import static cyberchat.common.Json.*;
import static cyberchat.server.Database.*;
public final class Streaks {
    public static final List<Integer> TIERS=List.of(10, 50, 100, 200, 300);
    private Streaks() {
    }
    public static long day(long ms) {
        return Instant.ofEpochMilli(ms).atZone(ZoneId.of("Europe/Rome")).toLocalDate().toEpochDay();
    }
    static JsonObject view(Connection c, String cid, String uid, long today) throws Exception {
        JsonObject row=one(c, "SELECT s.*,COALESCE(w.tier,0) AS wallpaper FROM streaks s LEFT JOIN streak_walls w ON w.conversation_id=s.conversation_id AND w.user_id=? WHERE s.conversation_id=?", uid, cid);
        if (!row.isEmpty() && l(row, "last_day")<today-1)row.addProperty("days", 0);
        return row;
    }
    static JsonObject action(Connection c, String uid, JsonObject p) throws Exception {
        String cid=require(p, "conversationId", 64);
        if (!s(requireMember(c, uid, cid), "kind").equals("direct"))throw new IllegalArgumentException("Scegli una chat privata");
        allowCommunication(c, uid, cid);
        String action=s(p, "action");
        JsonObject row=view(c, cid, uid, day(System.currentTimeMillis()));
        switch (action) {
            case "send" -> {
                if (!row.isEmpty())throw new IllegalArgumentException("Esiste già un uovo in questa chat");
                exec(c, "INSERT INTO streaks(conversation_id,inviter,status) VALUES(?,?,'pending')", cid, uid);
            }
            case "accept", "decline" -> {
                if (!s(row, "status").equals("pending")||s(row, "inviter").equals(uid))throw new IllegalArgumentException("Solo il destinatario può rispondere all’uovo");
                if (action.equals("accept"))exec(c, "UPDATE streaks SET status='active',accepted=? WHERE conversation_id=?", System.currentTimeMillis(), cid);
                else exec(c, "DELETE FROM streaks WHERE conversation_id=?", cid);
            }
            case "wall" -> {
                long tier=l(p, "tier");
                if (row.isEmpty()||tier!=0&&(!TIERS.contains((int)tier)||tier>l(row, "best")))throw new IllegalArgumentException("Sfondo ancora bloccato");
                exec(c, "INSERT INTO streak_walls(conversation_id,user_id,tier) VALUES(?,?,?) ON CONFLICT(conversation_id,user_id) DO UPDATE SET tier=excluded.tier", cid, uid, tier);
            }
            default -> throw new IllegalArgumentException("Azione uovo non valida");
        }
        return view(c, cid, uid, day(System.currentTimeMillis()));
    }
    public static void record(Connection c, String cid, String uid, long date) throws Exception {
        JsonObject row=one(c, "SELECT * FROM streaks WHERE conversation_id=? AND status='active'", cid);
        if (row.isEmpty()||l(row, "last_day")>=date)return;
        exec(c, "DELETE FROM streak_activity WHERE conversation_id=? AND day<?", cid, date);
        exec(c, "INSERT INTO streak_activity(conversation_id,day,user_id) VALUES(?,?,?) ON CONFLICT DO NOTHING", cid, date, uid);
        if (l(one(c, "SELECT COUNT(*) n FROM streak_activity WHERE conversation_id=? AND day=?", cid, date), "n")<2)return;
        long days=l(row, "last_day")==date-1?l(row, "days")+1:1;
        exec(c, "UPDATE streaks SET last_day=?,days=?,best=? WHERE conversation_id=?", date, days, Math.max(days, l(row, "best")), cid);
    }
}
