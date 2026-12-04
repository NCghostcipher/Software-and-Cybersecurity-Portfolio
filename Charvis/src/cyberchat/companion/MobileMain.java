package cyberchat.companion;
import cyberchat.client.controller.ChatController;
import cyberchat.common.Setup;
import java.io.Console;
import java.nio.file.*;
import java.util.Arrays;
/** An always-on trusted personal Java client can serve a phone without opening Swing. */
public final class MobileMain {
    public static void main(String[] args)throws Exception{
        if (args.length<1||args.length>2||!args[0].matches("[a-z0-9_]{3,24}"))throw new IllegalArgumentException("Uso: --mobile username [cartella-profilo]");
        Console terminal=System.console();
        if (terminal==null)throw new IllegalArgumentException("Avvia --mobile dal terminale del tuo PC");
        Setup.ensure();
        var config=Setup.load();
        String username=args[0];
        Path profile=args.length==2?Path.of(args[1]):Path.of("data", "mobile-clients", username);
        char[] password=terminal.readPassword("Password di %s: ", username);
        if (password==null)return;
        String otp=terminal.readLine("Codice a due fattori, se attivo (Invio per proseguire): ");
        try (var app=new ChatController()) {
            app.visible=false;
            try{
                app.loginBlocking(username, new String(password), otp==null?"":otp, config.getProperty("host"), Integer.parseInt(config.getProperty("port")), profile, config);
            } finally{
                Arrays.fill(password, '\0');
            }
            var identity=LocalHttps.load(config);
            try (var web=new MobileGateway(app, config, identity.context(), identity.address(), ()->false)) {
                terminal.printf("Apri https://%s:%d/ sul telefono. Certificato pubblico: %s%n", identity.address(), web.port(), identity.authority()==null?"certificato del gestore":identity.authority());
                while (true) {
                    terminal.printf("Codice monouso valido tre minuti: %s%n", web.newCode());
                    String line=terminal.readLine("Invio per un altro codice, oppure esci: ");
                    if (line==null||line.strip().equalsIgnoreCase("esci"))break;
                }
            }
        }
    }
}
