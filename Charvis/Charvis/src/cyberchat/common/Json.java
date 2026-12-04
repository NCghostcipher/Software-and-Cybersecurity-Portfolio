package cyberchat.common;

import com.google.gson.*;
import java.util.*;

/** Strict JSON helpers. Wire data is data, never Java serialization or executable HTML. */
public final class Json {
    public static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();
    private Json() {}
    public static JsonObject obj(Object... pairs) {
        JsonObject o = new JsonObject();
        for(int i=0;i<pairs.length;i+=2) o.add(pairs[i].toString(), GSON.toJsonTree(pairs[i+1]));
        return o;
    }
    public static String s(JsonObject o,String k) { return o.has(k)&&!o.get(k).isJsonNull()?o.get(k).getAsString():""; }
    public static long l(JsonObject o,String k) { return o.has(k)&&!o.get(k).isJsonNull()?o.get(k).getAsLong():0; }
    public static boolean b(JsonObject o,String k) { return o.has(k)&&o.get(k).getAsBoolean(); }
    public static JsonArray a(JsonObject o,String k) {return o.has(k)&&o.get(k).isJsonArray()?o.getAsJsonArray(k):new JsonArray();}
    public static JsonObject o(JsonObject o,String k) {return o.has(k)&&o.get(k).isJsonObject()?o.getAsJsonObject(k):new JsonObject();}
    public static List<String> strings(JsonArray a) {List<String> r=new ArrayList<>();a.forEach(e->r.add(e.getAsString()));return r;}
    public static JsonObject parse(String s){return JsonParser.parseString(s).getAsJsonObject();}
    public static String id(){return UUID.randomUUID().toString();}
    public static String require(JsonObject o,String k,int max) {
        String v=s(o,k).strip();if(v.isEmpty()||v.codePointCount(0,v.length())>max)throw new IllegalArgumentException("Campo non valido: "+k);return v;
    }
}
