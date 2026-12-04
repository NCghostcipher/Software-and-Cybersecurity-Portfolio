package cyberchat.common;

import java.net.*;
import java.security.*;
import java.security.cert.*;
import java.nio.file.*;
import java.util.*;
import javax.net.ssl.*;

/** A portable invitation contains one reachable endpoint and its public TLS fingerprint. */
public final class Room {
    private Room() {}
    public record Address(String host,int port,String pin,String fingerprint) {
        public Address {
            if(host==null || !host.matches("[a-zA-Z0-9.:%_-]{1,253}") || port<1 || port>65535)
                throw new IllegalArgumentException("Indirizzo o porta non validi");
            if(!pin.isEmpty()&&!pin.matches("[0-9]{8}")) throw new IllegalArgumentException("Il PIN contiene otto cifre");
            if(!fingerprint.isEmpty()&&!fingerprint.matches("[0-9a-fA-F]{64}")) throw new IllegalArgumentException("Impronta della stanza non valida");
        }
        public String invite(){return "charvis://"+(host.contains(":")?"["+host+"]":host)+":"+port+"/"+pin+"#"+fingerprint;}
    }
    public static Address parse(String raw,String host,int port) {
        String value=raw.strip();
        if(value.matches("[0-9]{8}"))return new Address(host,port,value,"");
        try{
            URI u=URI.create(value);
            if(!"charvis".equalsIgnoreCase(u.getScheme())||u.getUserInfo()!=null||u.getQuery()!=null||!u.getPath().matches("/[0-9]{8}"))throw new IllegalArgumentException();
            return new Address(u.getHost().replace("[","").replace("]",""),u.getPort(),u.getPath().substring(1),u.getFragment().toLowerCase(Locale.ROOT));
        }catch(Exception e){throw new IllegalArgumentException("Incolla l’invito completo oppure indica l’indirizzo dell’host e il PIN di otto cifre");}
    }
    public static boolean local(InetAddress peer) throws SocketException {
        if(peer.isLoopbackAddress())return true;
        for(NetworkInterface nic:Collections.list(NetworkInterface.getNetworkInterfaces()))for(InterfaceAddress addr:nic.getInterfaceAddresses()){
            byte[] a=addr.getAddress().getAddress(),b=peer.getAddress();int prefix=addr.getNetworkPrefixLength();
            if(a.length!=b.length||prefix<=0||prefix>a.length*8)continue;
            boolean same=true;
            for(int k=0;k<prefix;k++)if(((a[k/8]^b[k/8]) & (128 >>> (k%8)))!=0){same=false;break;}
            if(same)return true;
        }
        return false;
    }
    public static String lanHost() {
        try{for(NetworkInterface n:Collections.list(NetworkInterface.getNetworkInterfaces()))if(n.isUp()&&!n.isLoopback())
            for(InetAddress ip:Collections.list(n.getInetAddresses()))if(ip instanceof Inet4Address&&!ip.isLinkLocalAddress())return ip.getHostAddress();
        }catch(Exception ignored){}return "localhost";
    }
    public static String digest(java.security.cert.Certificate c) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(c.getEncoded()));
    }
    public static String serverFingerprint(Properties p)throws Exception {
        KeyStore ks=KeyStore.getInstance("PKCS12");
        try(var in=Files.newInputStream(Path.of(p.getProperty("tls.keystore","config/server.p12")))){ks.load(in,p.getProperty("tls.password").toCharArray());}
        for(String alias:Collections.list(ks.aliases()))if(ks.isKeyEntry(alias))return digest(ks.getCertificate(alias));
        throw new IllegalArgumentException("Certificato host assente");
    }
    public static SSLContext pinned(String fingerprint) throws Exception {
        if(!fingerprint.matches("[0-9a-fA-F]{64}"))throw new IllegalArgumentException("Impronta TLS non valida");
        X509TrustManager tm=new X509TrustManager(){
            public X509Certificate[] getAcceptedIssuers(){return new X509Certificate[0];}
            public void checkClientTrusted(X509Certificate[] certificates,String type)throws CertificateException{throw new CertificateException();}
            public void checkServerTrusted(X509Certificate[] chain,String type)throws CertificateException{
                try{if(chain.length<1||!fingerprint.equalsIgnoreCase(digest(chain[0])))throw new CertificateException("Il certificato è diverso da quello nell’invito");chain[0].checkValidity();}
                catch(CertificateException e){throw e;}catch(Exception e){throw new CertificateException(e);}
            }
        };
        SSLContext ctx=SSLContext.getInstance("TLSv1.3");ctx.init(null,new TrustManager[]{tm},null);Tls.rememberPin(ctx);return ctx;
    }
    /** Read only the public identity. The TLS handshake is deliberately rejected before application data. */
    public static String inspect(String host,int port)throws Exception{
        final String[] identity={null};
        X509TrustManager tm=new X509TrustManager(){
            public X509Certificate[] getAcceptedIssuers(){return new X509Certificate[0];}
            public void checkClientTrusted(X509Certificate[] a,String b)throws CertificateException{throw new CertificateException();}
            public void checkServerTrusted(X509Certificate[] a,String b)throws CertificateException{
                try{a[0].checkValidity();identity[0]=digest(a[0]);}catch(Exception e){throw new CertificateException(e);}
                throw new CertificateException("Lettura della sola identità pubblica");
            }
        };
        SSLContext ctx=SSLContext.getInstance("TLSv1.3");ctx.init(null,new TrustManager[]{tm},null);
        try(var s=(SSLSocket)ctx.getSocketFactory().createSocket()){s.connect(new InetSocketAddress(host,port),4500);s.setSoTimeout(5000);try{s.startHandshake();}catch(SSLException e){if(identity[0]==null)throw e;}}
        return identity[0];
    }
}
