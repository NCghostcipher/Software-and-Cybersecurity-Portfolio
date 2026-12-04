package cyberchat.client.ui;

import java.awt.*;
import java.awt.event.*;
import java.nio.file.Files;
import java.util.function.Predicate;
import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;

final class PhotoEditor extends JDialog {
    private final Picture preview=new Picture();
    private final JButton confirm;
    private final int limit;
    private String photo;
    PhotoEditor(Component parent,String title,String action,int limit,String current,JPanel fields,Predicate<String> submit){
        super(SwingUtilities.getWindowAncestor(parent),title,ModalityType.APPLICATION_MODAL);
        this.limit=limit;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        confirm=Ui.primary(action,()->{if(submit.test(photo))dispose();});
        preview.setPhoto(current);
        JPanel middle=new JPanel(new BorderLayout(0,8));
        middle.add(preview,BorderLayout.CENTER);
        middle.add(Ui.row(6,Ui.button("Scegli foto…",this::choose),Ui.button("Rimuovi foto",()->{photo="";preview.setPhoto("");confirm.requestFocusInWindow();})),BorderLayout.SOUTH);
        JPanel content=new JPanel(new BorderLayout(0,12));
        Ui.pad(content,16,18,16,18);
        content.add(Ui.col(Ui.heading(title,"file"),Ui.space(10),fields),BorderLayout.NORTH);
        content.add(middle,BorderLayout.CENTER);
        content.add(Ui.row(8,Ui.button("Annulla",this::dispose),confirm),BorderLayout.SOUTH);
        setContentPane(content);
        getRootPane().setDefaultButton(confirm);
        getRootPane().registerKeyboardAction(e->dispose(),KeyStroke.getKeyStroke("ESCAPE"),JComponent.WHEN_IN_FOCUSED_WINDOW);
        Rectangle screen=GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        setMinimumSize(new Dimension(Math.min(380,screen.width),Math.min(480,screen.height)));
        setSize(Math.min(550,screen.width),Math.min(610,screen.height));
        setLocationRelativeTo(parent);
    }
    void bindEnter(JComponent field){
        field.getInputMap().put(KeyStroke.getKeyStroke("ENTER"),"submitPhoto");
        field.getActionMap().put("submitPhoto",new AbstractAction(){public void actionPerformed(ActionEvent e){confirm.doClick();}});
        if(field instanceof JTextArea)field.getInputMap().put(KeyStroke.getKeyStroke("shift ENTER"),"insert-break");
    }
    private void choose(){
        JFileChooser chooser=new JFileChooser();
        chooser.setFileFilter(new FileNameExtensionFilter("Immagini","jpg","jpeg","png","bmp","gif"));
        if(chooser.showOpenDialog(this)!=JFileChooser.APPROVE_OPTION)return;
        try(var in=Files.newInputStream(chooser.getSelectedFile().toPath())){
            photo=ChatMedia.thumbnail(in,limit);preview.setPhoto(photo);confirm.requestFocusInWindow();
        }catch(Exception ex){Ui.error(this,ex);}
    }
    static final class Picture extends JPanel{
        private ImageIcon image;
        Picture(){setBackground(Theme.BG);setPreferredSize(new Dimension(260,180));setMinimumSize(new Dimension(10,10));}
        void setPhoto(String data){image=ChatMedia.icon(data);repaint();}
        protected void paintComponent(Graphics graphics){
            super.paintComponent(graphics);
            if(image==null){graphics.setColor(Theme.MUTED);graphics.drawString("Nessuna foto selezionata",12,24);return;}
            int w=image.getIconWidth(),h=image.getIconHeight();if(w<=0||h<=0)return;
            double scale=Math.min(getWidth()/(double)w,getHeight()/(double)h);
            int width=(int)Math.round(w*scale),height=(int)Math.round(h*scale);
            Graphics2D g=(Graphics2D)graphics.create();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(image.getImage(),(getWidth()-width)/2,(getHeight()-height)/2,width,height,null);g.dispose();
        }
    }
}
