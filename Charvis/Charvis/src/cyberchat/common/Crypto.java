package cyberchat.common;

import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
import javax.crypto.*;
import javax.crypto.spec.*;
import org.bouncycastle.crypto.generators.Argon2BytesGenerator;
import org.bouncycastle.crypto.params.Argon2Parameters;

public final class Crypto {
    private static final SecureRandom RANDOM=new SecureRandom();
    private Crypto() {}
    public static byte[] random(int n){byte[] b=new byte[n];RANDOM.nextBytes(b);return b;}
    public static String b64(byte[] b){return Base64.getEncoder().encodeToString(b);}
    public static byte[] un64(String s){return Base64.getDecoder().decode(s);}
    public static byte[] derive(char[] password,byte[] salt) {
        Argon2BytesGenerator g=new Argon2BytesGenerator();g.init(new Argon2Parameters.Builder(Argon2Parameters.ARGON2_id).withVersion(Argon2Parameters.ARGON2_VERSION_13).withMemoryAsKB(19456).withIterations(2).withParallelism(1).withSalt(salt).build());
        byte[] out=new byte[32];g.generateBytes(password,out);return out;
    }
    public static String hashPassword(String password){byte[] salt=random(16);return "argon2id$v19$m19456t2p1$"+b64(salt)+"$"+b64(derive(password.toCharArray(),salt));}
    public static boolean verify(String password,String stored){try{String[] p=stored.split("\\$");return MessageDigest.isEqual(un64(p[4]),derive(password.toCharArray(),un64(p[3])));}catch(Exception e){return false;}}
    public static byte[] seal(byte[] key,byte[] plain,String aad) throws GeneralSecurityException {
        byte[] nonce=random(12);Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,new SecretKeySpec(key,"AES"),new GCMParameterSpec(128,nonce));c.updateAAD(aad.getBytes(StandardCharsets.UTF_8));
        byte[] ct=c.doFinal(plain);return ByteBuffer.allocate(nonce.length+ct.length).put(nonce).put(ct).array();
    }
    public static byte[] open(byte[] key,byte[] sealed,String aad) throws GeneralSecurityException {
        if(sealed.length<28)throw new GeneralSecurityException("Archivio incompleto");Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.DECRYPT_MODE,new SecretKeySpec(key,"AES"),new GCMParameterSpec(128,Arrays.copyOf(sealed,12)));c.updateAAD(aad.getBytes(StandardCharsets.UTF_8));return c.doFinal(sealed,12,sealed.length-12);
    }
    public static String sha(byte[] b){try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(b));}catch(Exception e){throw new IllegalStateException(e);}}
    public static String totp(String secret,long time) {
        try{Mac mac=Mac.getInstance("HmacSHA1");mac.init(new SecretKeySpec(un64(secret),"HmacSHA1"));byte[] h=mac.doFinal(ByteBuffer.allocate(8).putLong(time/30000).array());int off=h[h.length-1]&15;int v=ByteBuffer.wrap(h,off,4).getInt()&0x7fffffff;return String.format("%06d",v%1000000);}catch(Exception e){throw new IllegalStateException(e);}
    }
    public static boolean verifyTotp(String secret,String code){if(!code.matches("[0-9]{6}"))return false;for(int i=-1;i<=1;i++)if(MessageDigest.isEqual(totp(secret,System.currentTimeMillis()+i*30000).getBytes(),code.getBytes()))return true;return false;}
    public static String base32(byte[] data){String chars="ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";StringBuilder r=new StringBuilder();int buf=0,bits=0;for(byte b:data){buf=(buf<<8)|(b&255);bits+=8;while(bits>=5){bits-=5;r.append(chars.charAt((buf>>>bits)&31));}}if(bits>0)r.append(chars.charAt((buf<<(5-bits))&31));return r.toString();}
}
