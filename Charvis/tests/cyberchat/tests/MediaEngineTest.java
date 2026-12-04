package cyberchat.tests;

import dev.onvoid.webrtc.*;
import dev.onvoid.webrtc.media.audio.*;
import java.util.concurrent.*;
import java.nio.*;

/** Two real native ICE/DTLS peers exchange a data channel message; no webcam/mic benchmark is implied. */
public final class MediaEngineTest {
    public static void main(String[] args) throws Exception {
        Thread watchdog=new Thread(()->{try{Thread.sleep(35000);System.err.println("MEDIA_TEST_TIMEOUT: richiede UDP e periferiche del sistema operativo disponibili");System.exit(2);}catch(InterruptedException ignored){}});watchdog.setDaemon(true);watchdog.start();
        AudioDeviceModule dummy=new AudioDeviceModule(AudioLayer.kDummyAudio);PeerConnectionFactory factory=new PeerConnectionFactory(dummy);RTCPeerConnection[] peers=new RTCPeerConnection[2];
        CountDownLatch received=new CountDownLatch(1);CompletableFuture<Void> ready=new CompletableFuture<>();
        peers[0]=factory.createPeerConnection(new RTCConfiguration(),new PeerConnectionObserver(){public void onIceCandidate(RTCIceCandidate c){if(peers[1]!=null)peers[1].addIceCandidate(c);}});
        peers[1]=factory.createPeerConnection(new RTCConfiguration(),new PeerConnectionObserver(){public void onIceCandidate(RTCIceCandidate c){peers[0].addIceCandidate(c);}public void onDataChannel(RTCDataChannel channel){channel.registerObserver(new RTCDataChannelObserver(){public void onBufferedAmountChange(long n){}public void onStateChange(){}public void onMessage(RTCDataChannelBuffer b){byte[] bytes=new byte[b.data.remaining()];b.data.get(bytes);if(new String(bytes,java.nio.charset.StandardCharsets.UTF_8).equals("Cyber Chat WebRTC"))received.countDown();}});}});
        RTCDataChannel channel=peers[0].createDataChannel("test",new RTCDataChannelInit());channel.registerObserver(new RTCDataChannelObserver(){public void onBufferedAmountChange(long n){}public void onMessage(RTCDataChannelBuffer b){}public void onStateChange(){if(channel.getState()==RTCDataChannelState.OPEN)ready.complete(null);}});
        CompletableFuture<RTCSessionDescription> offer=new CompletableFuture<>();peers[0].createOffer(new RTCOfferOptions(),create(offer));RTCSessionDescription o=offer.get(10,TimeUnit.SECONDS);set(peers[0],o,true);set(peers[1],o,false);CompletableFuture<RTCSessionDescription> answer=new CompletableFuture<>();peers[1].createAnswer(new RTCAnswerOptions(),create(answer));RTCSessionDescription a=answer.get(10,TimeUnit.SECONDS);set(peers[1],a,true);set(peers[0],a,false);ready.get(20,TimeUnit.SECONDS);channel.send(new RTCDataChannelBuffer(ByteBuffer.wrap("Cyber Chat WebRTC".getBytes(java.nio.charset.StandardCharsets.UTF_8)),false));if(!received.await(10,TimeUnit.SECONDS))throw new AssertionError("Nessun dato ricevuto");
        System.out.println("PASS JNI WebRTC caricato; due peer ICE/DTLS con scambio reale di dati");channel.close();peers[0].close();peers[1].close();factory.dispose();dummy.dispose();
    }
    static CreateSessionDescriptionObserver create(CompletableFuture<RTCSessionDescription> f){return new CreateSessionDescriptionObserver(){public void onSuccess(RTCSessionDescription d){f.complete(d);}public void onFailure(String e){f.completeExceptionally(new Exception(e));}};}
    static void set(RTCPeerConnection p,RTCSessionDescription d,boolean local) throws Exception {CompletableFuture<Void> f=new CompletableFuture<>();SetSessionDescriptionObserver observer=new SetSessionDescriptionObserver(){public void onSuccess(){f.complete(null);}public void onFailure(String e){f.completeExceptionally(new Exception(e));}};if(local)p.setLocalDescription(d,observer);else p.setRemoteDescription(d,observer);f.get(10,TimeUnit.SECONDS);}
}
