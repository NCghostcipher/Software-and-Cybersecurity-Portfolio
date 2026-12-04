package cyberchat.client.media;

import dev.onvoid.webrtc.PeerConnectionFactory;

/** The native engine's audio initialization is probed out of process to protect the Swing client. */
public final class MediaProbe {
    public static void main(String[] args){PeerConnectionFactory factory=new PeerConnectionFactory();factory.dispose();}
}
