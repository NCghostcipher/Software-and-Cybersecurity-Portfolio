package cyberchat.common;

import javax.net.ssl.*;
import java.nio.file.*;
import java.io.*;
import java.security.*;

public final class Tls {
    private Tls() {}
    private static final java.util.Set<SSLContext> PINS=java.util.Collections.synchronizedSet(java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>()));
    static void rememberPin(SSLContext c){PINS.add(c);}
    public static SSLContext context(Path store,String password,boolean server) throws Exception {
        KeyStore ks=KeyStore.getInstance("PKCS12");try(InputStream in=Files.newInputStream(store)){ks.load(in,password.toCharArray());}
        SSLContext ctx=SSLContext.getInstance("TLSv1.3");
        if(server){KeyManagerFactory km=KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());km.init(ks,password.toCharArray());ctx.init(km.getKeyManagers(),null,null);}
        else{TrustManagerFactory tm=TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());tm.init(ks);ctx.init(null,tm.getTrustManagers(),null);}return ctx;
    }
    public static SSLSocket connect(SSLContext ctx,String host,int port) throws Exception {
        SSLSocket s=(SSLSocket)ctx.getSocketFactory().createSocket();s.connect(new java.net.InetSocketAddress(host,port),7000);s.setSoTimeout(20000);s.setTcpNoDelay(true);
        SSLParameters params=s.getSSLParameters();if(!PINS.contains(ctx))params.setEndpointIdentificationAlgorithm("HTTPS");s.setSSLParameters(params);s.startHandshake();return s;
    }
}
