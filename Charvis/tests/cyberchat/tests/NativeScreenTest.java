package cyberchat.tests;

import dev.onvoid.webrtc.*;
import dev.onvoid.webrtc.media.audio.*;
import dev.onvoid.webrtc.media.video.*;
import dev.onvoid.webrtc.media.video.desktop.*;
import javax.swing.*;
import java.awt.*;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** Run on a graphical desktop. It shares only the colored QA window between local test peers. */
public final class NativeScreenTest {
    public static void main(String[] args)throws Exception{
        Thread watch=new Thread(()->{try{Thread.sleep(40000);System.err.println("Tempo di prova scaduto");System.exit(2);}catch(InterruptedException ignored){}});watch.setDaemon(true);watch.start();
        String external=System.getenv("CHARVIS_TEST_WINDOW");String title=external==null?"Charvis collaudo " + System.nanoTime():external;JFrame[] frame={null};if(external==null)SwingUtilities.invokeAndWait(()->{var f=new JFrame(title);frame[0]=f;var box=new JPanel();box.setBackground(Color.RED);f.add(box);f.setSize(480,320);f.setVisible(true);new Timer(200,e->box.setBackground(box.getBackground()==Color.RED?Color.BLUE:Color.RED)).start();});
        AudioDeviceModule dummy=new AudioDeviceModule(AudioLayer.kDummyAudio);PeerConnectionFactory factory=new PeerConnectionFactory(dummy);
        RTCConfiguration cfg=new RTCConfiguration();String url=System.getenv("CHARVIS_TEST_TURN");if(url!=null){var ice=new RTCIceServer();ice.urls=List.of(url);ice.username=System.getenv("CHARVIS_TEST_TURN_USERNAME");ice.password=System.getenv("CHARVIS_TEST_TURN_PASSWORD");cfg.iceServers.add(ice);}
        RTCPeerConnection[] peers=new RTCPeerConnection[2];var connected=new CountDownLatch(2);var frames=new AtomicInteger();var remoteVideo=new AtomicReference<VideoTrack>();
        var pending=List.of(new ConcurrentLinkedQueue<RTCIceCandidate>(),new ConcurrentLinkedQueue<RTCIceCandidate>());var ready=new AtomicBoolean(false);
        for(int i=0;i<2;i++){final int side=i;peers[i]=factory.createPeerConnection(cfg,new PeerConnectionObserver(){
            public void onIceCandidate(RTCIceCandidate c){pending.get(1-side).add(c);if(ready.get())drain(1-side);}
            private void drain(int s){RTCIceCandidate c;while((c=pending.get(s).poll())!=null)peers[s].addIceCandidate(c);}
            public void onConnectionChange(RTCPeerConnectionState state){if(state==RTCPeerConnectionState.CONNECTED)connected.countDown();}
            public void onTrack(RTCRtpTransceiver t){if(side==1&&t.getReceiver().getTrack() instanceof VideoTrack v){remoteVideo.set(v);v.addSink(f->{if(f.buffer.getWidth()>100)frames.incrementAndGet();});}}
        });}
        var audioSource=factory.createAudioSource(new AudioOptions());var audio=factory.createAudioTrack("spoken",audioSource);
        var dormant=new VideoDeviceSource();var camera=factory.createVideoTrack("camera",dormant);camera.setEnabled(false);
        var audioSender=peers[0].addTrack(audio,List.of("charvis"));var sender=peers[0].addTrack(camera,List.of("charvis"));
        var f=new CompletableFuture<RTCSessionDescription>();peers[0].createOffer(new RTCOfferOptions(),MediaEngineTest.create(f));var offer=f.get(5,TimeUnit.SECONDS);
        if(!offer.sdp.contains("m=video")||!offer.sdp.contains("m=audio"))throw new AssertionError("Offerta incompleta");System.out.println("PASS 1 offerta nativa audio con canale video negoziato e webcam spenta");
        MediaEngineTest.set(peers[0],offer,true);MediaEngineTest.set(peers[1],offer,false);var f2=new CompletableFuture<RTCSessionDescription>();peers[1].createAnswer(new RTCAnswerOptions(),MediaEngineTest.create(f2));var answer=f2.get(5,TimeUnit.SECONDS);
        MediaEngineTest.set(peers[1],answer,true);MediaEngineTest.set(peers[0],answer,false);ready.set(true);for(int i=0;i<2;i++){RTCIceCandidate ice;while((ice=pending.get(i).poll())!=null)peers[i].addIceCandidate(ice);}
        if(!connected.await(15,TimeUnit.SECONDS))throw new AssertionError("ICE nativo non connesso");System.out.println("PASS 2 due peer nativi connessi con audio e traccia video predisposta");
        boolean whole="1".equals(System.getenv("CHARVIS_TEST_DISPLAY"));DesktopCapturer captures=whole?new ScreenCapturer():new WindowCapturer();var sources=captures.getDesktopSources();
        System.out.println("Sorgenti cattura rilevate "+sources.size());var target=sources.stream().filter(x->whole||x.title.contains(title)).findFirst().orElseThrow(()->new IllegalStateException("Sorgente di collaudo non disponibile"));
        var screen=new VideoDesktopSource();screen.setSourceId(target.id,!whole);screen.setMaxFrameSize(640,480);screen.setFrameRate(12);var track=factory.createVideoTrack("screen",screen);
        screen.start();int before=frames.get();sender.replaceTrack(track);long until=System.nanoTime()+8_000_000_000L;while(frames.get()-before<3&&System.nanoTime()<until)Thread.sleep(100);
        if(frames.get()-before<3)throw new AssertionError("Nessun fotogramma dello schermo ricevuto");System.out.println("PASS 3 condivisione nativa della sorgente grafica di prova in chiamata audio, fotogrammi ricevuti "+(frames.get()-before));
        sender.replaceTrack(camera);screen.stop();System.out.println("PASS 4 ritorno alla traccia videocamera senza una seconda offerta SDP");
        peers[0].removeTrack(sender);peers[0].removeTrack(audioSender);for(var peer:peers)peer.close();
        track.dispose();screen.dispose();camera.dispose();dormant.dispose();audio.dispose();captures.dispose();factory.dispose();dummy.dispose();System.out.println("PASS 5 rilascio delle tracce e chiusura della sessione");if(frame[0]!=null)SwingUtilities.invokeAndWait(frame[0]::dispose);System.exit(0);
    }
}
