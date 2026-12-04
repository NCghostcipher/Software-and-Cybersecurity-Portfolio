package cyberchat.client.ui;

import javax.swing.*;
import java.awt.*;
import javax.sound.sampled.*;
import java.io.*;
import java.nio.file.*;
import java.util.function.*;

/** Recording only starts after the explicit Registra action. */
public final class VoiceRecorderDialog extends JDialog {
    private volatile boolean recording,paused;private ByteArrayOutputStream bytes;private TargetDataLine line;private Path temp;private final AudioFormat format=new AudioFormat(16000,16,1,true,false);private Clip playback;
    private final JLabel status=Ui.label("Il microfono è spento",13,Theme.MUTED);
    public VoiceRecorderDialog(Window owner,Consumer<Path> send){super(owner,"Messaggio vocale",ModalityType.APPLICATION_MODAL);JPanel p=Ui.col(Ui.heading("Messaggio vocale","mic"),Ui.space(18),status,Ui.space(20),Ui.row(8,Ui.button("Registra",this::start),Ui.button("Pausa / riprendi",()->{paused=!paused;status.setText(paused?"Registrazione in pausa":"● Registrazione in corso");}),Ui.button("Ferma",this::stop)),Ui.space(16),Ui.row(8,Ui.button("Riascolta",this::listen),Ui.button("Annulla",this::dispose),Ui.primary("Invia vocale",()->{stop();if(temp==null){Ui.error(this,new Exception("Registra prima un messaggio"));return;}send.accept(temp);dispose();})));Ui.pad(p,30,30,30,30);setContentPane(p);pack();setLocationRelativeTo(owner);setDefaultCloseOperation(DISPOSE_ON_CLOSE);addWindowListener(new java.awt.event.WindowAdapter(){public void windowClosed(java.awt.event.WindowEvent e){recording=false;if(line!=null)line.close();if(playback!=null)playback.close();if(temp!=null)temp.toFile().deleteOnExit();}});}
    private void start(){if(recording)return;try{line=(TargetDataLine)AudioSystem.getLine(new DataLine.Info(TargetDataLine.class,format));line.open(format);line.start();recording=true;paused=false;bytes=new ByteArrayOutputStream();status.setText("● Registrazione in corso · massimo 5 minuti");Thread.ofVirtual().start(()->{byte[] buf=new byte[3200];while(recording&&bytes.size()<16000*2*300){int n=line.read(buf,0,buf.length);if(n>0&&!paused)bytes.write(buf,0,n);}if(recording)SwingUtilities.invokeLater(this::stop);});}catch(Exception e){Ui.error(this,new Exception("Microfono non disponibile o permesso negato"));}}
    private void stop(){if(!recording)return;recording=false;line.stop();line.close();try{byte[] data=bytes.toByteArray();temp=Files.createTempFile("cyberchat-voice-",".wav");try(AudioInputStream in=new AudioInputStream(new ByteArrayInputStream(data),format,data.length/format.getFrameSize())){AudioSystem.write(in,AudioFileFormat.Type.WAVE,temp.toFile());}status.setText(String.format("Registrazione pronta · %.1f secondi",data.length/32000d));}catch(Exception e){Ui.error(this,e);}}
    private void listen(){stop();if(temp==null)return;try{if(playback!=null)playback.close();playback=AudioSystem.getClip();playback.open(AudioSystem.getAudioInputStream(temp.toFile()));playback.start();}catch(Exception e){Ui.error(this,new Exception("Uscita audio non disponibile"));}}
}
