package cyberchat.server;
import com.google.gson.*;
import java.sql.*;
import java.util.*;
import static cyberchat.common.Json.*;
import static cyberchat.server.Database.*;
final class SocialService {
    private static final String PROFILE="u.id,u.name,u.username,u.bio,u.color";
    private static final String POST="p.id,p.author,u.name,u.username,p.kind,p.caption,p.alternative,p.captions,p.silent,p.mime,p.size_bytes,p.created";
    // Both directions of a block are private. The caller binds the viewer twice.
    private static String visible(String author) {
        return "NOT EXISTS(SELECT 1 FROM relations r WHERE r.state='blocked' AND ((r.owner=? AND r.other="+author+") OR (r.other=? AND r.owner="+author+")))";
    }
    static boolean blocked(Connection c, String uid, String other) throws SQLException {
        return !one(c, "SELECT 1 FROM relations WHERE state='blocked' AND ((owner=? AND other=?) OR (owner=? AND other=?))", uid, other, other, uid).isEmpty();
    }
    static JsonObject post(Connection c, String uid, String post) throws Exception {
        JsonObject row=one(c, "SELECT "+POST+" FROM social_posts p JOIN users u ON u.id=p.author WHERE p.id=? AND p.published=1 AND "+visible("p.author"), post, uid, uid);
        if (row.isEmpty())throw new IllegalArgumentException("Pubblicazione non disponibile");
        return row;
    }
    private static void counts(Connection c, String uid, JsonObject post) throws Exception {
        String id=s(post, "id");
        post.addProperty("likes", l(one(c, "SELECT COUNT(*) n FROM social_likes WHERE post_id=?", id), "n"));
        post.addProperty("liked", !one(c, "SELECT 1 FROM social_likes WHERE post_id=? AND user_id=?", id, uid).isEmpty());
        post.addProperty("comments", l(one(c, "SELECT COUNT(*) n FROM social_comments m WHERE post_id=? AND "+visible("m.author"), id, uid, uid), "n"));
    }
    private static JsonObject profile(Connection c, String uid, String other) throws Exception {
        JsonObject data=one(c, "SELECT "+PROFILE+",a.photo FROM users u LEFT JOIN portraits a ON a.user_id=u.id WHERE u.id=? AND "+visible("u.id"), other, uid, uid);
        if (data.isEmpty())throw new IllegalArgumentException("Profilo non disponibile");
        data.add("interests", query(c, "SELECT tag FROM social_interests WHERE user_id=? ORDER BY tag", other));
        data.addProperty("following", !one(c, "SELECT 1 FROM social_follows WHERE follower=? AND followee=?", uid, other).isEmpty());
        data.addProperty("followers", l(one(c, "SELECT COUNT(*) n FROM social_follows f WHERE f.followee=? AND "+visible("f.follower"), other, uid, uid), "n"));
        data.addProperty("follows", l(one(c, "SELECT COUNT(*) n FROM social_follows f WHERE f.follower=? AND "+visible("f.followee"), other, uid, uid), "n"));
        return data;
    }
    private static JsonArray page(Connection c, String uid, JsonObject p) throws Exception {
        String profile=s(p, "user"), type=s(p, "kind");
        String filter=profile.isEmpty()?"":" AND p.author=?";
        List<Object> args=new ArrayList<>(List.of(uid, uid));
        if (!profile.isEmpty())args.add(profile);
        if (type.equals("reel"))filter+=" AND p.kind='reel'";
        if (p.has("before")) {
            filter+=" AND (p.created<? OR (p.created=? AND p.id<?))";
            args.add(l(p, "before"));
            args.add(l(p, "before"));
            args.add(s(p, "cursor"));
        }
        JsonArray rows=query(c, "SELECT "+POST+" FROM social_posts p JOIN users u ON u.id=p.author WHERE p.published=1 AND "+visible("p.author")+filter+" ORDER BY p.created DESC,p.id DESC LIMIT 8", args.toArray());
        for (JsonElement v:rows)counts(c, uid, v.getAsJsonObject());
        return rows;
    }
    private static JsonArray suggestions(Connection c, String uid, JsonObject p) throws Exception {
        String term=s(p, "search").toLowerCase(Locale.ROOT).strip();
        if (term.length()>40)throw new IllegalArgumentException("Ricerca troppo lunga");
        return query(c, "SELECT "+PROFILE+",(SELECT COUNT(*) FROM social_interests i JOIN social_interests j ON j.tag=i.tag WHERE i.user_id=? AND j.user_id=u.id) AS common_tags,(SELECT COUNT(*) FROM relations a JOIN relations b ON a.other=b.other WHERE a.owner=? AND b.owner=u.id AND a.state='accepted' AND b.state='accepted') AS mutual FROM users u WHERE u.id<>? AND "+visible("u.id")+" AND (LOWER(u.username) LIKE ? OR LOWER(u.name) LIKE ?) "+(term.isEmpty()?"AND NOT EXISTS(SELECT 1 FROM social_follows f WHERE f.follower=? AND f.followee=u.id) ":"AND u.id<>? ")+" ORDER BY mutual DESC,common_tags DESC,u.username LIMIT 32", uid, uid, uid, uid, uid, "%"+term+"%", "%"+term+"%", uid);
    }
    static JsonObject handle(Connection c, String uid, JsonObject p,boolean strict) throws Exception {
        String op=require(p, "op", 30), other=s(p, "user");
        if (op.startsWith("COIN_")||op.startsWith("AGE_"))return CoinClub.handle(c, uid, op, p,strict);
        if (op.startsWith("CASINO_"))return Casino.handle(c,uid,op,p);
        switch (op) {
            case "STREAK": return Streaks.action(c, uid, p);
            case "SOUNDS": return obj("items", query(c, "SELECT id,label FROM soundboard_effects ORDER BY id"));
            case "SUGGEST": return obj("items", suggestions(c, uid, p));
            case "PERSON": return profile(c, uid, other.isEmpty()?uid:other);
            case "PROFILE_SAVE":
            case "INTERESTS": {
                if (op.equals("PROFILE_SAVE")) {
                    String bio=s(p, "bio");
                    if (bio.length()>240)throw new IllegalArgumentException("Massimo 240 caratteri nella bio");
                    exec(c, "UPDATE users SET name=?,bio=? WHERE id=?", require(p, "name", 60), bio, uid);
                    if (p.has("photo")) {
                        String photo=s(p, "photo");
                        if (photo.length()>26000||!photo.matches("[A-Za-z0-9+/=]*"))throw new IllegalArgumentException("Foto non valida");
                        exec(c, "INSERT INTO portraits(user_id,photo) VALUES(?,?) ON CONFLICT(user_id) DO UPDATE SET photo=excluded.photo", uid, photo);
                    }
                }
                LinkedHashSet<String> tags=new LinkedHashSet<>();
                for (String val:strings(a(p, "tags"))) {
                    String tag=val.strip().toLowerCase(Locale.ROOT);
                    if (!tag.isEmpty()) {
                        if (tag.length()>36||tags.size()>=8)throw new IllegalArgumentException("Massimo otto interessi di 36 caratteri");
                        tags.add(tag);
                    }
                }
                exec(c, "DELETE FROM social_interests WHERE user_id=?", uid);
                for (String tag:tags)exec(c, "INSERT INTO social_interests(user_id,tag) VALUES(?,?)", uid, tag);
                return obj();
            }
            case "FOLLOW": {
                if (uid.equals(other))throw new IllegalArgumentException("Seleziona un’altra persona");
                profile(c, uid, other);
                if (b(p, "on"))exec(c, "INSERT INTO social_follows(follower,followee) VALUES(?,?) ON CONFLICT DO NOTHING", uid, other);
                else exec(c, "DELETE FROM social_follows WHERE follower=? AND followee=?", uid, other);
                return profile(c, uid, other);
            }
            case "PEOPLE": {
                profile(c, uid, other);
                boolean incoming=s(p, "direction").equals("followers");
                return obj("items", query(c, "SELECT "+PROFILE+" FROM social_follows f JOIN users u ON u.id=f."+(incoming?"follower":"followee")+" WHERE f."+(incoming?"followee":"follower")+"=? AND "+visible("u.id")+" AND u.username>? ORDER BY u.username LIMIT 30", other, uid, uid, s(p, "after")));
            }
            case "FEED": return obj("items", page(c, uid, p));
            case "POST_CREATE": {
                String kind=require(p, "kind", 8), caption=require(p, "caption", 600), alt=s(p, "alternative").strip(), vtt=s(p, "captions").strip(), mime=s(p, "mime"), nonce=require(p, "nonce", 64);
                boolean silent=b(p, "silent");
                if (!Set.of("post", "photo", "reel").contains(kind)||alt.length()>600||vtt.length()>12000)throw new IllegalArgumentException("Contenuto non valido");
                if (kind.equals("photo")&&(!Set.of("image/jpeg", "image/png").contains(mime)||alt.isEmpty()))throw new IllegalArgumentException("Servono una foto PNG/JPEG e un testo alternativo");
                if (kind.equals("reel")&&(!mime.equals("video/mp4")||alt.isEmpty()||!silent&&!validCaptions(vtt)))throw new IllegalArgumentException("Per il reel servono MP4, descrizione e sottotitoli WebVTT per il parlato");
                if (kind.equals("post")&&!mime.isEmpty())throw new IllegalArgumentException("Formato del post non valido");
                exec(c, "INSERT INTO social_posts(id,author,kind,caption,alternative,captions,silent,mime,published,created,nonce) VALUES(?,?,?,?,?,?,?,?,?,?,?) ON CONFLICT(author,nonce) DO NOTHING", id(), uid, kind, caption, alt, vtt, silent?1:0, mime, kind.equals("post")?1:0, System.currentTimeMillis(), nonce);
                return one(c, "SELECT id,published FROM social_posts WHERE author=? AND nonce=?", uid, nonce);
            }
            case "POST": {
                JsonObject row=post(c, uid, require(p, "post", 64));
                counts(c, uid, row);
                return row;
            }
            case "LIKE", "COMMENT", "COMMENTS": {
                String id=require(p, "post", 64);
                post(c, uid, id);
                if (op.equals("LIKE")) {
                    if (b(p, "on"))exec(c, "INSERT INTO social_likes(post_id,user_id) VALUES(?,?) ON CONFLICT DO NOTHING", id, uid);
                    else exec(c, "DELETE FROM social_likes WHERE post_id=? AND user_id=?", id, uid);
                } else if (op.equals("COMMENT"))exec(c, "INSERT INTO social_comments(id,post_id,author,body,created,nonce) VALUES(?,?,?,?,?,?) ON CONFLICT(post_id,author,nonce) DO NOTHING", id(), id, uid, require(p, "text", 500), System.currentTimeMillis(), require(p, "nonce", 64));
                else return obj("items", query(c, "SELECT m.id,u.name,m.body,m.created FROM social_comments m JOIN users u ON u.id=m.author WHERE m.post_id=? AND "+visible("m.author")+" ORDER BY m.created DESC,m.id DESC LIMIT 60", id, uid, uid));
                return obj();
            }
            case "POST_DELETE": {
                String id=require(p, "post", 64);
                if (one(c, "SELECT id FROM social_posts WHERE id=? AND author=?", id, uid).isEmpty())throw new IllegalArgumentException("Pubblicazione non tua");
                exec(c, "DELETE FROM social_comments WHERE post_id=?", id);
                exec(c, "DELETE FROM social_likes WHERE post_id=?", id);
                exec(c, "DELETE FROM social_posts WHERE id=?", id);
                return obj();
            }
            default: throw new IllegalArgumentException("Operazione social non valida");
        }
    }
    private static boolean validCaptions(String text) {
        return text.startsWith("WEBVTT")&&java.util.regex.Pattern.compile("(?m)^([0-9]{2}:)?[0-9]{2}:[0-9]{2}[.][0-9]{3} --> ([0-9]{2}:)?[0-9]{2}:[0-9]{2}[.][0-9]{3}[^\\n]*\\n[^\\n]+").matcher(text).find();
    }
    static boolean readOnly(String op) {
        return Set.of("SOUNDS", "AGE_VIEW", "PERSON", "PEOPLE", "FEED", "POST", "COMMENTS", "SUGGEST", "COIN_INFO", "COIN_HOME", "CASINO_INFO").contains(op);
    }
}
