package cyberchat.companion;
import cyberchat.common.*;
import javax.net.ssl.SSLContext;
import java.io.*;
import java.net.*;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.util.*;
/** Per-installation trust anchor for the paired browser, independent from the chat certificate. */
public final class LocalHttps {
    public record Identity(SSLContext context, String address, Path authority) {
    }
    public static synchronized Identity load(Properties client) throws Exception {
        if (client.containsKey("companion.keystore")) {
            String host=client.getProperty("companion.hostname", "localhost");
            if (!host.matches("[A-Za-z0-9.-]{1,253}"))throw new IllegalArgumentException("Nome host HTTPS non valido");
            String secret=System.getenv("CHARVIS_WEB_TLS_PASSWORD");
            if (secret==null)throw new IllegalArgumentException("Imposta CHARVIS_WEB_TLS_PASSWORD sul client");
            return new Identity(Tls.context(Path.of(client.getProperty("companion.keystore")), secret, true), host, null);
        }
        String address=NetworkInterface.networkInterfaces().filter(net->{
            try{
                return net.isUp()&&!net.isLoopback();
            } catch (Exception e) {
                return false;
            }
        })
        .flatMap(NetworkInterface::inetAddresses).filter(a->a instanceof Inet4Address&&a.isSiteLocalAddress()).map(InetAddress::getHostAddress).findFirst().orElse("127.0.0.1");
        if (client.containsKey("companion.address"))address=InetAddress.getByName(client.getProperty("companion.address")).getHostAddress();
        Path dir=Path.of("data", "companion-tls", address.replace(':', '_'));
        Files.createDirectories(dir);
        String pass=client.getProperty("tls.password");
        Path key=dir.resolve("https.p12"), ca=dir.resolve("Charvis-CA.crt");
        try (var ch=FileChannel.open(dir.resolve("setup.lock"), StandardOpenOption.CREATE, StandardOpenOption.WRITE);
        var lock=ch.lock()) {
            if (!Files.exists(key)||!Files.exists(ca)) {
                Path tmp=Files.createTempDirectory(dir, "key-");
                try{
                    String san="SAN=dns:localhost,ip:127.0.0.1"+(address.equals("127.0.0.1")?"":",ip:"+address);
                    tool(tmp, pass, "-genkeypair", "-alias", "ca", "-keystore", "ca.p12", "-dname", "CN=Charvis Companion Local CA", "-ext", "BC:critical=ca:true,pathlen:0", "-ext", "KU:critical=keyCertSign,cRLSign", "-keyalg", "EC", "-groupname", "secp256r1", "-validity", "3650");
                    tool(tmp, pass, "-exportcert", "-rfc", "-alias", "ca", "-keystore", "ca.p12", "-file", "ca.crt");
                    tool(tmp, pass, "-genkeypair", "-alias", "web", "-dname", "CN=Charvis Companion", "-keystore", "leaf.p12", "-keyalg", "EC", "-groupname", "secp256r1");
                    tool(tmp, pass, "-certreq", "-alias", "web", "-keystore", "leaf.p12", "-file", "leaf.csr");
                    tool(tmp, pass, "-gencert", "-alias", "ca", "-keystore", "ca.p12", "-infile", "leaf.csr", "-outfile", "leaf.crt", "-rfc", "-ext", san, "-ext", "EKU=serverAuth", "-ext", "KU:critical=digitalSignature", "-validity", "365");
                    tool(tmp, pass, "-importcert", "-alias", "ca", "-keystore", "leaf.p12", "-file", "ca.crt", "-noprompt");
                    tool(tmp, pass, "-importcert", "-alias", "web", "-keystore", "leaf.p12", "-file", "leaf.crt", "-noprompt");
                    Files.move(tmp.resolve("ca.crt"), ca, StandardCopyOption.REPLACE_EXISTING);
                    Files.move(tmp.resolve("leaf.p12"), key, StandardCopyOption.REPLACE_EXISTING);
                } finally{
                    try (var files=Files.list(tmp)) {
                        for (Path f:files.toList())Files.deleteIfExists(f);
                    }Files.deleteIfExists(tmp);
                }
            }
        }return new Identity(Tls.context(key, pass, true), address, ca);
    }
    private static void tool(Path dir, String pass, String... args) throws Exception {
        var cmd=new ArrayList<String>();
        cmd.add(Path.of(System.getProperty("java.home"), "bin", System.getProperty("os.name").startsWith("Windows")?"keytool.exe":"keytool").toString());
        cmd.addAll(List.of(args));
        cmd.addAll(List.of("-storepass:env", "CHARVIS_STORE_SECRET"));
        ProcessBuilder pb=new ProcessBuilder(cmd).directory(dir.toFile()).redirectErrorStream(true);
        pb.environment().put("CHARVIS_STORE_SECRET", pass);
        Process p=pb.start();
        String output=new String(p.getInputStream().readAllBytes());
        if (p.waitFor()!=0)throw new IOException("Configurazione HTTPS non riuscita: "+output);
    }
}
