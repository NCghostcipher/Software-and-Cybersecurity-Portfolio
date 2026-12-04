package cyberchat.client.ui;

import cyberchat.client.controller.ChatController;
import cyberchat.client.service.FileTransferService;
import com.google.gson.JsonObject;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.util.Base64;
import javax.imageio.*;
import javax.imageio.stream.ImageInputStream;
import javax.sound.sampled.*;
import javax.swing.*;
import static cyberchat.common.Json.*;

public final class ChatMedia {
    private ChatMedia() {}

    public static String thumbnail(InputStream input, int limit) throws IOException {
        try (ImageInputStream stream = ImageIO.createImageInputStream(input)) {
            var readers = ImageIO.getImageReaders(stream);
            if (!readers.hasNext()) throw new IOException("Formato immagine non supportato");
            var reader = readers.next();
            try {
                reader.setInput(stream);
                int w = reader.getWidth(0), h = reader.getHeight(0);
                int sample = Math.max(1, Math.max(w, h) / limit);
                var param = reader.getDefaultReadParam();
                param.setSourceSubsampling(sample, sample, 0, 0);
                BufferedImage source = reader.read(0, param);
                double scale = Math.min(1d, limit / (double)Math.max(w, h));
                var out = new BufferedImage(Math.max(1,(int)(w*scale)), Math.max(1,(int)(h*scale)), BufferedImage.TYPE_INT_RGB);
                Graphics2D g = out.createGraphics();
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                g.drawImage(source,0,0,out.getWidth(),out.getHeight(),null);
                g.dispose();
                var bytes = new ByteArrayOutputStream();
                ImageIO.write(out,"jpeg",bytes);
                return Base64.getEncoder().encodeToString(bytes.toByteArray());
            } finally { reader.dispose(); }
        }
    }
    public static ImageIcon icon(String data) {
        if (data.isEmpty() || data.length()>100000) return null;
        try {return new ImageIcon(Base64.getDecoder().decode(data));}
        catch(IllegalArgumentException error) {return null;}
    }
    public static void controls(JPanel body, JsonObject m, ChatController app) {
        JsonObject content=o(m,"content");
        String name=s(content,"name").toLowerCase(java.util.Locale.ROOT);
        ImageIcon preview=icon(s(content,"preview"));
        if(preview!=null) body.add(new JLabel(preview));
        boolean audio=name.endsWith(".wav");
        boolean image=name.matches(".*[.](jpg|jpeg|png|bmp|gif)");
        boolean text=name.matches(".*[.](txt|csv|md|log|json)");
        if(!audio && !image && !text) return;
        if(image && preview==null){
            JLabel legacy=new JLabel("Caricamento anteprima…");
            legacy.setPreferredSize(new Dimension(180,120));body.add(legacy);
            new SwingWorker<ImageIcon,Void>(){
                protected ImageIcon doInBackground() throws Exception{
                    byte[] data=new FileTransferService(app).read(s(m,"conversation_id"),content,n->{});
                    return icon(thumbnail(new ByteArrayInputStream(data),180));
                }
                protected void done(){try{legacy.setIcon(get());legacy.setText("");}catch(Exception ex){legacy.setText("Anteprima non disponibile");}}
            }.execute();
        }
        String label=audio?"▶  Ascolta vocale":image?"Apri immagine":"Leggi documento";
        JButton button=new JButton(label);
        Clip[] playback={null};
        button.addHierarchyListener(e->{
            if(!button.isDisplayable() && playback[0]!=null) playback[0].close();
        });
        button.addActionListener(e->{
            if(playback[0]!=null && playback[0].isOpen()){playback[0].close();playback[0]=null;button.setText(label);return;}
            button.setEnabled(false);button.setText("Caricamento…");
            new SwingWorker<Object,Void>() {
                protected Object doInBackground() throws Exception {
                    byte[] data=new FileTransferService(app).read(s(m,"conversation_id"),content,n->{});
                    if(audio) {
                        try(var in=AudioSystem.getAudioInputStream(new ByteArrayInputStream(data))){
                            Clip clip=AudioSystem.getClip();
                            try {clip.open(in);return clip;} catch(Exception ex){clip.close();throw ex;}
                        }
                    }
                    if(name.endsWith(".gif")&&data.length<=8*1024*1024){var animated=new ImageIcon(data);if(animated.getIconWidth()>0&&animated.getIconWidth()<=1000&&animated.getIconHeight()<=800)return animated;}
                    if(image) return new ImageIcon(Base64.getDecoder().decode(thumbnail(new ByteArrayInputStream(data),800)));
                    return new String(data,0,Math.min(32000,data.length),java.nio.charset.StandardCharsets.UTF_8);
                }
                protected void done(){
                    button.setText(label);button.setEnabled(true);
                    try{
                        Object result=get();
                        if(result instanceof Clip clip){
                            if(!button.isShowing()){clip.close();return;}
                            playback[0]=clip;
                            clip.addLineListener(ev->{if(ev.getType()==LineEvent.Type.STOP)SwingUtilities.invokeLater(()->{
                                if(playback[0]==clip){playback[0]=null;clip.close();button.setText(label);}
                            });});
                            button.setText("■  Ferma");clip.start();
                        } else if(result instanceof ImageIcon img) JOptionPane.showMessageDialog(button,new JScrollPane(new JLabel(img)),name,JOptionPane.PLAIN_MESSAGE);
                        else {JTextArea area=new JTextArea((String)result,20,52);area.setEditable(false);area.setLineWrap(true);JOptionPane.showMessageDialog(button,new JScrollPane(area),name,JOptionPane.PLAIN_MESSAGE);}
                    }catch(Exception ex){Ui.error(button,ex);}
                }
            }.execute();
        });
        body.add(button);
    }
}
