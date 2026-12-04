package cyberchat.client.media;

import javax.sound.sampled.*;
import java.io.*;
import java.util.Map;

public final class Sounds {
    public static final Map<String,String> LABELS=Map.of("chime","Campanello","orbit","Orbita","echo","Eco");
    private Sounds(){}
    public static byte[] wav(String effect) throws IOException {
        if(!LABELS.containsKey(effect))throw new IllegalArgumentException("Effetto non disponibile");
        int rate=22050,n=rate*7/10;byte[] pcm=new byte[n*2];
        double[] notes=switch(effect){case "chime"->new double[]{660,880,1100};case "orbit"->new double[]{390,520,780};default->new double[]{770,580,440};};
        for(int i=0;i<n;i++){double t=(double)i/rate;int j=Math.min(2,(int)(t/.2));double phase=t-.2*j;
            double wave=Math.sin(2*Math.PI*notes[j]*phase)*Math.exp(-9*phase)*Math.min(1,phase*90)*Math.min(1,(n-i)/300.0);
            short sample=(short)(wave*5200);pcm[i*2]=(byte)sample;pcm[i*2+1]=(byte)(sample>>8);}
        var bytes=new ByteArrayOutputStream();try(var in=new AudioInputStream(new ByteArrayInputStream(pcm),new AudioFormat(rate,16,1,true,false),n)){AudioSystem.write(in,AudioFileFormat.Type.WAVE,bytes);}return bytes.toByteArray();
    }
    public static void play(String effect){Thread.startVirtualThread(()->{try(var in=AudioSystem.getAudioInputStream(new ByteArrayInputStream(wav(effect)))){Clip clip=AudioSystem.getClip();clip.addLineListener(e->{if(e.getType()==LineEvent.Type.STOP)clip.close();});clip.open(in);clip.start();}catch(Exception ignored){}});}
}
