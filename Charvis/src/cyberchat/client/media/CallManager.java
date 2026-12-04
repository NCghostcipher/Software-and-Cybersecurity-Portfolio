package cyberchat.client.media;

import cyberchat.client.controller.*;
import cyberchat.client.ui.*;
import com.google.gson.*;
import dev.onvoid.webrtc.*;
import dev.onvoid.webrtc.media.*;
import dev.onvoid.webrtc.media.audio.*;
import dev.onvoid.webrtc.media.video.*;
import dev.onvoid.webrtc.media.video.desktop.*;
import javax.swing.*;
import java.awt.*;
import java.awt.image.*;
import java.nio.*;
import java.util.*;
import java.util.List;
import java.util.concurrent.*;
import static cyberchat.common.Json.*;

/** Native WebRTC acquisition, Opus/video codecs, ICE and DTLS-SRTP. No media uses the chat queue. */
public final class CallManager implements AutoCloseable {
    private final ChatController app;private final Window owner;private final Properties config;
    private final ExecutorService media=Executors.newSingleThreadExecutor(r->{Thread t=new Thread(r,"cyberchat-media");t.setDaemon(true);return t;});
    private final Map<String,Peer> peers=new LinkedHashMap<>();
    private PeerConnectionFactory factory;private AudioTrackSource audioSource;private AudioTrack audio;
    private VideoDeviceSource camera;private VideoTrack video;private VideoDesktopSource screen;private VideoTrack screenTrack;
    private JDialog dialog;private final JPanel grid=Ui.panel(new GridLayout(0,2,12,12),Theme.BG);private final JLabel state=Ui.label("In attesa…",13,Theme.MUTED);
    private final Set<String> invited=new HashSet<>();
    private String direction="Uscita", outcome="";
    private void record(String status){if(!callId.isEmpty())app.recordCall(callId,cid,mode,direction,status);}
    private volatile JDialog incomingDialog;
    private final Map<String,Long> effectTimes=new HashMap<>();
    private volatile boolean soundEnabled=true;
    public boolean busy(){return !callId.isEmpty();}
    private void sounds(){
        JPopupMenu menu=new JPopupMenu();
        Sounds.LABELS.forEach((key,label)->{JMenuItem choice=new JMenuItem(label);choice.addActionListener(e->media.submit(()->{
            if(started==0||peers.isEmpty()||!allowEffect(app.userId))return;
            if(soundEnabled)Sounds.play(key);
            for(String peer:peers.keySet())signal(peer,"SOUND",obj("effect",key));
            SwingUtilities.invokeLater(()->state.setText("Effetto · "+label));
        }));menu.add(choice);});
        JCheckBoxMenuItem enabled=new JCheckBoxMenuItem("Ascolta effetti",soundEnabled);enabled.addActionListener(e->soundEnabled=enabled.isSelected());menu.add(enabled);menu.show(dialog.getContentPane(),22,dialog.getContentPane().getHeight()-76);
    }
    private boolean allowEffect(String uid){long time=System.currentTimeMillis();if(time-effectTimes.getOrDefault(uid,0L)<750)return false;effectTimes.put(uid,time);return true;}
    private volatile String callId="",cid="",mode="audio";private boolean muted,cameraActive;private JButton camButton,screenButton;private VideoCanvas localPreview;private long started;
    private final javax.swing.Timer duration=new javax.swing.Timer(1000,e->{if(started>0)state.setText("In chiamata · "+((System.currentTimeMillis()-started)/60000)+":"+String.format("%02d",((System.currentTimeMillis()-started)/1000)%60));});
    private final class Peer {final String uid;final RTCPeerConnection pc;RTCRtpSender videoSender,audioSender;final Queue<RTCIceCandidate> ice=new ArrayDeque<>();boolean remote;Peer(String uid,RTCPeerConnection pc){this.uid=uid;this.pc=pc;}}
    public CallManager(ChatController app,Window owner,Properties config){this.app=app;this.owner=owner;this.config=config;app.onSignal=e->media.submit(()->{try{receive(e);}catch(Throwable ex){outcome="Errore multimediale";end(true);fail(ex);}});}
    public void start(String mode){if(app.mobileBusy.getAsBoolean()){Ui.error(owner,new Exception("È già attiva una chiamata sul browser associato"));return;}if(!callId.isEmpty()){if(dialog!=null)dialog.toFront();return;}JsonObject cv=app.conversation(app.activeId);List<String> participants=a(cv,"members").asList().stream().map(e->s(e.getAsJsonObject(),"id")).filter(id->!id.equals(app.userId)&&app.online(id)).toList();if(participants.isEmpty()){app.recordCall(id(),app.activeId,mode,"Uscita","Nessun contatto online");Ui.error(owner,new Exception("Nessun altro membro è online"));return;}if(participants.size()>(mode.equals("video")?3:7)){Ui.error(owner,new Exception("Limite: 4 partecipanti video, 8 audio"));return;}this.mode=mode;cid=app.activeId;callId=id();String attempt=callId;java.util.concurrent.CompletableFuture.delayedExecutor(45,TimeUnit.SECONDS).execute(()->{if(!media.isShutdown())media.submit(()->{if(attempt.equals(callId)&&started==0){outcome="Senza risposta";end(true);}});});direction="Uscita";outcome="";record("In attesa");showDialog();media.submit(()->{try{initMedia();for(String p:participants){invited.add(p);signal(p,"INVITE",obj("mode",mode));}}catch(Throwable e){outcome="Errore multimediale";end(true);fail(e);}});}
    private void initMedia(){if(factory!=null)return;preflight();factory=new PeerConnectionFactory();AudioOptions options=new AudioOptions();options.echoCancellation=true;options.noiseSuppression=true;options.autoGainControl=true;audioSource=factory.createAudioSource(options);audio=factory.createAudioTrack("microphone",audioSource);
        camera=new VideoDeviceSource();video=factory.createVideoTrack("camera",camera);video.setEnabled(false);
        if(mode.equals("video"))try{activateCamera();}catch(Exception e){hint("Webcam non disponibile. Chiamata audio attiva.");}
    }
    private void hint(String message){SwingUtilities.invokeLater(()->{state.setText(message);if(camButton!=null)camButton.setText(cameraActive?"Spegni videocamera":"Attiva videocamera");if(screenButton!=null)screenButton.setText(screen!=null?"Interrompi condivisione":"Condividi schermo");});}
    private void activateCamera(){
        var devices=MediaDevices.getVideoCaptureDevices();if(devices.isEmpty())throw new IllegalStateException("Nessuna webcam disponibile. Controlla periferica e permessi.");
        var device=devices.get(0);var caps=MediaDevices.getVideoCaptureCapabilities(device);camera.setVideoCaptureDevice(device);
        caps.stream().min(Comparator.comparingInt(c->Math.abs(c.width-640)+Math.abs(c.height-480)+4*Math.abs(c.frameRate-24))).ifPresent(camera::setVideoCaptureCapability);
        camera.start();video.setEnabled(true);cameraActive=true;
        if(localPreview==null){localPreview=new VideoCanvas();localPreview.getAccessibleContext().setAccessibleName("Anteprima videocamera locale");video.addSink(localPreview);}
        var preview=localPreview;SwingUtilities.invokeLater(()->{if(preview.getParent()!=grid)grid.add(preview);preview.setVisible(true);grid.revalidate();grid.repaint();});hint("Videocamera attiva");
    }
    private void toggleCamera(){media.submit(()->{if(factory==null||callId.isEmpty())return;try{if(cameraActive){video.setEnabled(false);camera.stop();cameraActive=false;var preview=localPreview;if(preview!=null)SwingUtilities.invokeLater(()->preview.setVisible(false));hint("Videocamera spenta");}else activateCamera();}catch(Throwable e){hint("Videocamera non disponibile");fail(e);}});}
    private void preflight(){try{String javaExecutable=java.nio.file.Path.of(System.getProperty("java.home"),"bin",System.getProperty("os.name").startsWith("Windows")?"java.exe":"java").toString();Process probe=new ProcessBuilder(javaExecutable,"-cp",System.getProperty("java.class.path"),"cyberchat.client.media.MediaProbe").redirectError(ProcessBuilder.Redirect.DISCARD).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();if(!probe.waitFor(8,TimeUnit.SECONDS)){probe.destroyForcibly();throw new IllegalStateException("Controllo periferiche scaduto. Verifica microfono e uscita audio");}if(probe.exitValue()!=0)throw new IllegalStateException("Il motore audio non riesce ad aprire le periferiche. Controlla microfono, altoparlanti e permessi del sistema");}catch(java.io.IOException|InterruptedException e){throw new IllegalStateException("Impossibile verificare il motore media",e);}}
    private Peer peer(String uid){Peer old=peers.get(uid);if(old!=null)return old;RTCConfiguration cfg=new RTCConfiguration();String stun=config.getProperty("media.stun","");if(!stun.isBlank()){RTCIceServer ice=new RTCIceServer();ice.urls=List.of(stun);cfg.iceServers.add(ice);}String turn=config.getProperty("media.turn","");if(!turn.isBlank()){RTCIceServer ice=new RTCIceServer();ice.urls=List.of(turn);ice.username=config.getProperty("media.turn.username","");ice.password=config.getProperty("media.turn.password","");cfg.iceServers.add(ice);}
        RTCPeerConnection pc=factory.createPeerConnection(cfg,new PeerConnectionObserver(){
            public void onIceCandidate(RTCIceCandidate ice){media.submit(()->signal(uid,"ICE",obj("mid",ice.sdpMid,"index",ice.sdpMLineIndex,"sdp",ice.sdp)));}
            public void onConnectionChange(RTCPeerConnectionState s){SwingUtilities.invokeLater(()->{state.setText(s.toString());if(s==RTCPeerConnectionState.CONNECTED){if(!callId.isEmpty()&&started==0){started=System.currentTimeMillis();record("In corso");duration.start();}}});}
            public void onTrack(RTCRtpTransceiver t){MediaStreamTrack track=t.getReceiver().getTrack();if(track instanceof VideoTrack remote){VideoCanvas view=new VideoCanvas();remote.addSink(view);SwingUtilities.invokeLater(()->{grid.add(view);grid.revalidate();grid.repaint();});}}
        });Peer p=new Peer(uid,pc);p.audioSender=pc.addTrack(audio,List.of("cyberchat"));p.videoSender=pc.addTrack(screenTrack!=null?screenTrack:video,List.of("cyberchat"));peers.put(uid,p);return p;
    }
    private void offer(Peer p){p.pc.createOffer(new RTCOfferOptions(),new CreateSessionDescriptionObserver(){public void onSuccess(RTCSessionDescription d){p.pc.setLocalDescription(d,observer(()->signal(p.uid,"OFFER",obj("sdp",d.sdp))));}public void onFailure(String error){fail(new Exception(error));}});}
    private SetSessionDescriptionObserver observer(Runnable after){return new SetSessionDescriptionObserver(){public void onSuccess(){media.submit(after);}public void onFailure(String error){fail(new Exception(error));}};}
    private void signal(String uid,String action,JsonObject content){try{String signalId=id();JsonObject encrypted=app.crypto.encrypt(content,a(app.conversation(cid),"devices"),cid+":"+signalId);app.network.request("CALL_SIGNAL",obj("conversationId",cid,"to",uid,"action",action,"callId",callId,"signalId",signalId,"payload",encrypted)).exceptionally(e->{fail(e);return null;});}catch(Exception e){fail(e);}}
    private void receive(JsonObject e) throws Exception {String incoming=s(e,"callId"),action=s(e,"action"),uid=s(e,"from");JsonObject content=app.crypto.decrypt(obj("id","signal:"+s(e,"signalId"),"conversation_id",s(e,"conversationId"),"client_id",s(e,"signalId"),"device",s(e,"fromDevice"),"payload",o(e,"payload")));
        if(action.equals("INVITE")){if(!callId.isEmpty()&&!callId.equals(incoming)){app.recordCall(incoming,s(e,"conversationId"),s(content,"mode"),"Entrata","Occupato");String old=callId,oldCid=cid;callId=incoming;cid=s(e,"conversationId");signal(uid,"BUSY",obj());callId=old;cid=oldCid;return;}if(callId.isEmpty()){direction="Entrata";outcome="";app.recordCall(incoming,s(e,"conversationId"),s(content,"mode"),direction,"In attesa");callId=incoming;cid=s(e,"conversationId");mode=s(content,"mode");invited.add(uid);
                SwingUtilities.invokeLater(()->{
                    if(!incoming.equals(callId))return;
                    JDialog prompt=new JDialog(owner,"Chiamata in arrivo",Dialog.ModalityType.MODELESS);
                    incomingDialog=prompt;
                    Runnable reject=()->media.submit(()->{if(!incoming.equals(callId))return;signal(uid,"REJECT",obj());outcome="Rifiutata";end(false);});
                    Runnable accept=()->{prompt.dispose();media.submit(()->{if(!incoming.equals(callId))return;try{
                        initMedia();peer(uid);invited.remove(uid);signal(uid,"ACCEPT",obj());SwingUtilities.invokeLater(this::showDialog);
                    }catch(Throwable ex){outcome="Errore multimediale";end(true);fail(ex);}});};
                    var panel=Ui.col(Ui.title(app.name(uid),22),Ui.space(8),Ui.label(mode.equals("video")?"Videochiamata · microfono e webcam":"Chiamata audio · microfono",14,Theme.MUTED),Ui.space(18),Ui.row(8,Ui.button("Rifiuta",reject),Ui.primary("Rispondi",accept)));
                    Ui.pad(panel,24,24,24,24);prompt.setContentPane(panel);prompt.pack();prompt.setLocationRelativeTo(owner);
                    prompt.setDefaultCloseOperation(JDialog.DO_NOTHING_ON_CLOSE);prompt.addWindowListener(new java.awt.event.WindowAdapter(){public void windowClosing(java.awt.event.WindowEvent event){reject.run();}});
                    prompt.setVisible(true);
                });return;}peer(uid);signal(uid,"ACCEPT",obj());return;}
        if(!incoming.equals(callId))return;
        switch(action){case "SOUND":{String effect=s(content,"effect");if(started>0&&peers.containsKey(uid)&&Sounds.LABELS.containsKey(effect)&&allowEffect(uid)){if(soundEnabled)Sounds.play(effect);SwingUtilities.invokeLater(()->state.setText("Effetto · "+Sounds.LABELS.get(effect)));}break;}
            case "ACCEPT":invited.remove(uid);offer(peer(uid));{List<String> ids=new ArrayList<>(peers.keySet());ids.add(app.userId);for(String participant:new ArrayList<>(peers.keySet()))signal(participant,"PEERS",obj("users",ids));}break;
            case "PEERS":for(String participant:strings(a(content,"users")))if(!participant.equals(app.userId)&&!peers.containsKey(participant)&&app.userId.compareTo(participant)<0&&a(app.conversation(cid),"members").asList().stream().anyMatch(m->s(m.getAsJsonObject(),"id").equals(participant))){peer(participant);signal(participant,"INVITE",obj("mode",mode));}break;
            case "OFFER":{Peer p=peer(uid);p.pc.setRemoteDescription(new RTCSessionDescription(RTCSdpType.OFFER,s(content,"sdp")),observer(()->{p.remote=true;while(!p.ice.isEmpty())p.pc.addIceCandidate(p.ice.poll());p.pc.createAnswer(new RTCAnswerOptions(),new CreateSessionDescriptionObserver(){public void onSuccess(RTCSessionDescription d){p.pc.setLocalDescription(d,observer(()->signal(uid,"ANSWER",obj("sdp",d.sdp))));}public void onFailure(String error){fail(new Exception(error));}});}));break;}
            case "ANSWER":{Peer p=peer(uid);p.pc.setRemoteDescription(new RTCSessionDescription(RTCSdpType.ANSWER,s(content,"sdp")),observer(()->{p.remote=true;while(!p.ice.isEmpty())p.pc.addIceCandidate(p.ice.poll());}));break;}
            case "ICE":{Peer p=peer(uid);RTCIceCandidate ice=new RTCIceCandidate(s(content,"mid"),(int)l(content,"index"),s(content,"sdp"));if(p.remote)p.pc.addIceCandidate(ice);else p.ice.add(ice);break;}
            case "REJECT":case "BUSY":case "END":{invited.remove(uid);Peer p=peers.remove(uid);if(p!=null)closePeer(p);if(peers.isEmpty()&&invited.isEmpty()){outcome=action.equals("REJECT")?"Rifiutata":action.equals("BUSY")?"Occupato":started==0?(direction.equals("Entrata")?"Persa":"Senza risposta"):"Terminata";end(false);}break;}
        }
    }
    private void showDialog(){if(dialog!=null){dialog.setVisible(true);return;}dialog=new JDialog(owner,"Charvis · "+(mode.equals("video")?"Videochiamata":"Chiamata audio"),Dialog.ModalityType.MODELESS);dialog.setSize(950,670);dialog.setLocationRelativeTo(owner);JPanel root=Ui.panel(new BorderLayout(20,20),Theme.BG);Ui.pad(root,28,28,28,28);root.add(Ui.col(Ui.heading(app.conversationName(app.conversation(cid)),mode.equals("video")?"video":"phone"),Ui.space(9),state),BorderLayout.NORTH);grid.removeAll();grid.add(Ui.col(new JLabel(new Icons("phone",72,Theme.CYAN)),Ui.space(20),Ui.title(mode.equals("video")?"Videochiamata":"Chiamata audio",22)));if(cameraActive&&localPreview!=null)grid.add(localPreview);root.add(grid);camButton=Ui.button(cameraActive?"Spegni videocamera":"Attiva videocamera",this::toggleCamera);screenButton=Ui.button("Condividi schermo",this::shareScreen);root.add(Ui.row(6,Ui.button("Soundboard",this::sounds),Ui.button("Microfono on / off",()->media.submit(()->{muted=!muted;if(audio!=null)audio.setEnabled(!muted);SwingUtilities.invokeLater(()->state.setText(muted?"Microfono disattivato":"Microfono attivo"));})),camButton,screenButton,Ui.primary("Termina chiamata",()->media.submit(()->end(true)))),BorderLayout.SOUTH);dialog.setContentPane(root);dialog.setDefaultCloseOperation(JDialog.DO_NOTHING_ON_CLOSE);dialog.addWindowListener(new java.awt.event.WindowAdapter(){public void windowClosing(java.awt.event.WindowEvent e){media.submit(()->end(true));}});dialog.setVisible(true);}
    private void switchTrack(VideoTrack next,VideoTrack old){var changed=new ArrayList<RTCRtpSender>();try{for(Peer p:peers.values()){p.videoSender.replaceTrack(next);changed.add(p.videoSender);}}catch(RuntimeException error){for(var sender:changed)sender.replaceTrack(old);throw error;}}
    private void shareScreen(){media.submit(()->{
        if(factory==null||callId.isEmpty())return;
        try{
            if(screen!=null){switchTrack(video,screenTrack);screen.stop();screenTrack.dispose();screen.dispose();screenTrack=null;screen=null;hint("Condivisione terminata");return;}
            var capture=new ScreenCapturer();try{
                var sources=capture.getDesktopSources();if(sources.isEmpty())throw new IllegalStateException("Nessuno schermo disponibile. Verifica i permessi di cattura.");
                String[] labels=new String[sources.size()];for(int i=0;i<labels.length;i++)labels[i]=(i+1)+" · "+(sources.get(i).title.isBlank()?"Schermo":sources.get(i).title);
                String[] pick={null};SwingUtilities.invokeAndWait(()->pick[0]=(String)JOptionPane.showInputDialog(dialog,"Scegli lo schermo da mostrare","Condividi schermo",JOptionPane.PLAIN_MESSAGE,null,labels,labels[0]));
                if(pick[0]==null)return;var src=new VideoDesktopSource();VideoTrack track=null;
                try{src.setSourceId(sources.get(Arrays.asList(labels).indexOf(pick[0])).id,false);src.setFrameRate(15);src.setMaxFrameSize(1280,720);track=factory.createVideoTrack("schermo",src);src.start();switchTrack(track,video);screen=src;screenTrack=track;hint("Stai condividendo lo schermo");}
                catch(Throwable e){try{src.stop();}catch(Throwable ignored){}if(track!=null)track.dispose();src.dispose();throw e;}
            }finally{capture.dispose();}
        }catch(Throwable e){fail(e);}
    });}
    private void closePeer(Peer p){try{if(p.videoSender!=null)p.pc.removeTrack(p.videoSender);if(p.audioSender!=null)p.pc.removeTrack(p.audioSender);}finally{p.pc.close();}}
    private void end(boolean notify){if(callId.isEmpty())return;record(outcome.isEmpty()?(started==0?"Annullata":"Terminata"):outcome);Set<String> contacts=new HashSet<>(peers.keySet());contacts.addAll(invited);invited.clear();if(notify)for(String uid:contacts)signal(uid,"END",obj());for(Peer p:peers.values())closePeer(p);peers.clear();if(screen!=null){screen.stop();if(screenTrack!=null)screenTrack.dispose();screenTrack=null;screen.dispose();screen=null;}if(camera!=null&&cameraActive)camera.stop();if(audio!=null){audio.dispose();audio=null;}if(video!=null){if(localPreview!=null)video.removeSink(localPreview);video.dispose();video=null;}if(camera!=null){camera.dispose();camera=null;}cameraActive=false;muted=false;localPreview=null;if(audioSource!=null){audioSource=null;}if(factory!=null){factory.dispose();factory=null;}callId="";started=0;SwingUtilities.invokeLater(()->{duration.stop();if(incomingDialog!=null){incomingDialog.dispose();incomingDialog=null;}if(dialog!=null)dialog.dispose();dialog=null;});}
    private void fail(Throwable e){SwingUtilities.invokeLater(()->Ui.error(owner,new Exception("Media non disponibile: "+(e.getMessage()==null?e.getClass().getSimpleName():e.getMessage()))));}
    public void close(){media.submit(()->end(true));media.shutdown();}
    private static final class VideoCanvas extends JPanel implements VideoTrackSink {
        volatile BufferedImage image;long last;
        VideoCanvas(){setBackground(new Color(0x151D32));setPreferredSize(new Dimension(360,280));}
        public void onVideoFrame(VideoFrame frame){long now=System.nanoTime();if(now-last<40000000)return;last=now;I420Buffer b=frame.buffer.toI420();try{int w=b.getWidth(),h=b.getHeight();BufferedImage im=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);int[] pixels=((DataBufferInt)im.getRaster().getDataBuffer()).getData();ByteBuffer ys=b.getDataY(),us=b.getDataU(),vs=b.getDataV();for(int y=0;y<h;y++)for(int x=0;x<w;x++){int yy=(ys.get(y*b.getStrideY()+x)&255)-16,u=(us.get((y/2)*b.getStrideU()+x/2)&255)-128,v=(vs.get((y/2)*b.getStrideV()+x/2)&255)-128;int r=clamp((298*yy+409*v+128)>>8),g=clamp((298*yy-100*u-208*v+128)>>8),bl=clamp((298*yy+516*u+128)>>8);pixels[y*w+x]=(r<<16)|(g<<8)|bl;}image=im;repaint();}finally{b.release();}}
        static int clamp(int x){return Math.max(0,Math.min(255,x));}
        protected void paintComponent(Graphics g){super.paintComponent(g);BufferedImage im=image;if(im!=null){double s=Math.min(getWidth()/(double)im.getWidth(),getHeight()/(double)im.getHeight());int w=(int)(im.getWidth()*s),h=(int)(im.getHeight()*s);g.drawImage(im,(getWidth()-w)/2,(getHeight()-h)/2,w,h,null);}}
    }
}
