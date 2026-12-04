package cyberchat.client.ui;
import cyberchat.client.controller.ChatController;
import cyberchat.common.*;
import cyberchat.launcher.ConnectionChooser;
import cyberchat.server.*;
import cyberchat.tests.SocialTest;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.*;
import java.util.function.Predicate;
import javax.imageio.ImageIO;
import javax.swing.*;
import static cyberchat.common.Json.*;

/** Paints the real Swing panels and drives their controls against two authenticated clients. */
public final class PanelTest{
    static int total;static Path dir;static String step="";
    static <T>T edt(Callable<T> f)throws Exception{var task=new FutureTask<>(f);SwingUtilities.invokeLater(task);return task.get(10,TimeUnit.SECONDS);}
    static void ok(String s){System.out.println("PASS "+(++total)+" "+s);}
    static Component find(Container c,Predicate<Component> f){for(var x:c.getComponents()){if(!x.isVisible())continue;if(f.test(x))return x;if(x instanceof Container box){var r=find(box,f);if(r!=null)return r;}}return null;}
    static Component waitFor(Container r,Predicate<Component> p)throws Exception{long until=System.nanoTime()+6_000_000_000L;while(System.nanoTime()<until){var x=edt(()->find(r,p));if(x!=null)return x;Thread.sleep(30);}throw new AssertionError("Controllo mancante: "+step);}
    static void shown(Container r,String text)throws Exception{step=text;waitFor(r,x->x instanceof JLabel l&&Objects.toString(l.getText(),"").contains(text)||x instanceof AbstractButton b&&Objects.toString(b.getText(),"").contains(text)||x instanceof JTextArea t&&t.getText().contains(text));}
    static void click(Container r,String name)throws Exception{step=name;var b=(AbstractButton)waitFor(r,x->x instanceof AbstractButton btn&&(name.equals(btn.getText())||name.equals(btn.getToolTipText())));edt(()->{b.doClick();return true;});}
    static void layout(Container c){c.doLayout();for(var x:c.getComponents())if(x instanceof Container sub)layout(sub);}
    static void save(JComponent c,int w,int h,String name)throws Exception{if(dir==null)return;edt(()->{c.setSize(w,h);layout(c);BufferedImage im=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);var g=im.createGraphics();c.printAll(g);g.dispose();ImageIO.write(im,"png",dir.resolve(name+".png").toFile());return true;});}
    static <T extends DeskPage>T activate(T p)throws Exception{edt(()->{p.app.liveListeners.add(e->SwingUtilities.invokeLater(()->p.live(e)));p.load();return true;});return p;}
    public static void main(String[] args)throws Exception{try{run(args);System.out.println("COLLAUDO PANNELLI "+total);System.exit(0);}catch(Throwable t){t.printStackTrace();System.exit(1);}}
    static void run(String[] args)throws Exception{
        if(args.length>0){dir=Path.of(args[0]);Files.createDirectories(dir);}Setup.ensure();var cfg=Setup.load();cfg.setProperty("port","22443");var sc=SocialTest.settings("config/server.properties");Path tmp=Files.createTempDirectory("charvis-pannelli");sc.setProperty("port","22443");sc.setProperty("files.port","22444");sc.setProperty("database.url","jdbc:sqlite:"+tmp.resolve("server.db"));
        var holder=new Room.Address[1];var chooser=edt(()->{Theme.install(Theme.defaults());return ConnectionChooser.form("Utente demo",cfg,r->holder[0]=r);});save(chooser,680,530,"Connessione");click(chooser,"Stanza con PIN");shown(chooser,"PIN di otto cifre");click(chooser,"Rete locale");click(chooser,"Connetti");if(holder[0]==null||!holder[0].pin().isEmpty())throw new AssertionError();ok("Rete locale, PIN e conferma dal form di connessione");
        try(var server=new ServerMain(sc);var a=new ChatController();var b=new ChatController()){
            server.start();SocialTest.login(a,"alice",tmp,cfg);SocialTest.login(b,"bruno",tmp,cfg);SocialTest.friends(a,b);String cid=s(a.network.call("CONVERSATION_CREATE",obj("kind","direct","members",List.of(b.userId))),"id");a.syncBlocking();b.syncBlocking();
            var view=edt(()->{var m=new MainView(b);m.select(cid);return m;});a.typing(cid,true);shown(view,"alice sta scrivendo");a.typing(cid,false);ok("Indicatore di digitazione nella testata Swing");
            for(String nav:List.of("Giochi","Social","Sala +18","Telefono","Stanza","Accessibilità"))shown(view,nav);ok("Barra desktop con le sei destinazioni");
            var sp=activate(edt(()->new SocialPage(a,route->{})));click(sp.tools,"Pubblica");var caption=(JTextArea)waitFor(sp.body,c->c instanceof JTextArea t&&"Didascalia".equals(t.getAccessibleContext().getAccessibleName()));edt(()->{caption.setText("Benvenuti nel social locale di Charvis");return true;});click(sp.body,"Pubblica");shown(sp.body,"Condividi in chat");shown(sp.body,"Benvenuti nel social");click(sp.tools,"Feed");shown(sp.body,"Condividi in chat");save(sp,800,450,"Social");ok("Creazione di un post dal modulo Swing e lettura del risultato");
            click(sp.tools,"Il mio profilo");shown(sp.body,"Modifica profilo");shown(sp.body,"Benvenuti nel social");ok("Contenuto pubblicato anche nel profilo");click(sp.tools,"Persone");shown(sp.body,"bruno");ok("Scoperta di persone dalla schermata desktop");
            var coin=activate(edt(()->new CoinPage(a)));shown(coin.body,"Crea tavolo");save(coin,800,590,"Sala_monete");click(coin.body,"Crea tavolo");shown(coin.body,"Lancia la moneta");click(coin.body,"Lancia la moneta");shown(coin.body,"È uscita");ok("Tavolo nativo giocato senza autenticazione aggiuntiva");
            var casino=activate(edt(()->new CasinoPage(a)));
            shown(casino.body,"Gioca subito a Blackjack");click(casino.body,"Gioca subito a Blackjack");
            shown(casino.body,"Le tue carte");
            if(edt(()->find(casino.body,c->c instanceof AbstractButton btn&&btn.getText().equals("Stai")))!=null){
                click(casino.body,"Stai");
            }
            shown(casino.body,"Risultato");click(casino.tools,"Roulette");
            shown(casino.body,"Gira subito la Roulette");click(casino.body,"Gira subito la Roulette");
            click(casino.body,"Gira la roulette");shown(casino.body,"È uscito il numero");
            shown(casino.body,"Gioca ancora");ok("Blackjack e roulette con pulsanti Swing: partite solitarie completate");
            var solo=activate(edt(()->new SoloGamePage(a,"scacchi")));
            shown(solo.body,"È il tuo turno");click(solo.body,"e2 · Pedone bianco");click(solo.body,"e4 · vuota");
            shown(solo.body,"Il computer sta giocando");
            shown(solo.body,"È il tuo turno");ok("Scacchi contro PC: mossa del giocatore e risposta automatica");
            for(String k:java.util.List.of("scopa","briscola")){
                var practice=activate(edt(()->new SoloGamePage(a,k)));
                shown(practice.body,"Le tue carte");
                var first=(AbstractButton)edt(()->find(practice.body,c->c instanceof AbstractButton btn&&btn.getText().contains(" di ")));
                if(first==null)throw new AssertionError("Nessuna carta selezionabile in "+k);
                edt(()->{first.doClick();return true;});
                shown(practice.body,"Il computer sta giocando");
                ok(k+" contro PC: prima carta giocata");
            }
            int created=cyberchat.server.DemoAccounts.create(server.db);
            if(created!=3||cyberchat.server.DemoAccounts.create(server.db)!=0)throw new AssertionError("Account demo non idempotenti");
            try(var connection=server.db.connection()){for(String demo:cyberchat.server.DemoAccounts.USERS){
                var row=cyberchat.server.Database.one(connection,"SELECT password,admin FROM users WHERE username=?",demo);
                if(l(row,"admin")!=0||!cyberchat.common.Crypto.verify(cyberchat.server.DemoAccounts.PASSWORD,s(row,"password")))throw new AssertionError("Account demo non valido: "+demo);
            }}
            ok("Tre account demo con password verificata, non amministratori e senza duplicati");
            try(var demoA=new ChatController();var demoB=new ChatController()){
                demoA.loginBlocking("prova_alice",cyberchat.server.DemoAccounts.PASSWORD,"","localhost",22443,tmp.resolve("demo_alice"),cfg);
                demoB.loginBlocking("prova_bruno",cyberchat.server.DemoAccounts.PASSWORD,"","localhost",22443,tmp.resolve("demo_bruno"),cfg);
                if(!demoA.relation(demoB.userId).equals("accepted")||!demoB.relation(demoA.userId).equals("accepted"))throw new AssertionError("Le amicizie demo non sono attive");
                var newGame=demoA.network.call("GAME",obj("op","invite","guest",demoB.userId,"kind","scacchi","minutes",5,"nonce",id()));
                var ready=demoB.network.call("GAME",obj("op","accept","id",s(newGame,"id"),"revision",l(newGame,"revision"),"nonce",id()));
                if(!s(ready,"state").equals("playing"))throw new AssertionError("Demo multiplayer non avviato");
                var coins=demoA.network.call("SOCIAL",obj("op","CASINO_CREATE","kind","roulette","stake",5,"guest",demoB.userId,"bet","rosso","nonce",id()));
                demoB.network.call("SOCIAL",obj("op","CASINO_ACCEPT","table",s(coins,"id"),"bet","nero"));
                var end=demoA.network.call("SOCIAL",obj("op","CASINO_SPIN","table",s(coins,"id")));
                if(!s(end,"state").equals("done"))throw new AssertionError("Demo roulette tra amici non conclusa");
                ok("Accesso reale di due account demo via TLS, partita e roulette multiplayer");
            }
            var ga=activate(edt(()->new GamePage(a,b.userId)));var gb=activate(edt(()->new GamePage(b,a.userId)));click(ga.body,"Invita alla partita");shown(ga.body,"Invito inviato");click(gb.body,"Scacchi con alice · Invito");click(gb.body,"Accetta");shown(ga.body,"Tocca a te");ok("Invito dalla selezione amico e accettazione nel secondo pannello");
            click(ga.body,"e2 · pedone bianco");click(ga.body,"e4 · vuota");shown(gb.body,"Ultima mossa · e2e4");save(gb,800,700,"Scacchi");ok("Mossa dalla scacchiera e posizione presente sul secondo client");
            var board=activate(edt(()->new BoardPage(a,cid)));shown(board.body,"Spessore");shown(board.body,"Salva PNG");ok("Lavagna con controlli da tastiera e salvataggio PNG");
            var high=Theme.preset("Accessibile");high.addProperty("uiScale",200);Theme.install(high);if(Theme.contrast(Theme.TEXT,Theme.BG)<7||!Theme.reduceMotion||Theme.font(15,0).getSize()!=30)throw new AssertionError();Theme.install(Theme.defaults());ok("Tema ad alto contrasto, caratteri doppi e movimento ridotto");
        }
    }
}
