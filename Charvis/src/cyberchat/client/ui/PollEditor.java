package cyberchat.client.ui;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.function.BiConsumer;

final class PollEditor {
    static void open(Component parent, BiConsumer<String,java.util.List<String>> submit) {
        JDialog dialog=new JDialog(SwingUtilities.getWindowAncestor(parent),"Crea un sondaggio",Dialog.ModalityType.APPLICATION_MODAL);
        JPanel panel=Ui.col();
        Ui.pad(panel,22,24,22,24);
        JTextField question=Ui.field("Es. Quando ci incontriamo?");
        panel.add(Ui.heading("Crea un sondaggio","chat"));panel.add(Ui.space(14));
        panel.add(new JLabel("Domanda"));panel.add(question);panel.add(Ui.space(14));
        JPanel rows=Ui.col();panel.add(rows);
        var fields=new ArrayList<JTextField>();
        JButton add=new JButton("+ Aggiungi opzione");
        Runnable append=()->{
            JTextField field=Ui.field("Risposta "+(fields.size()+1));
            fields.add(field);rows.add(field);rows.add(Ui.space(5));
            add.setEnabled(fields.size()<10);dialog.pack();field.requestFocusInWindow();
        };
        add.addActionListener(e->append.run());panel.add(add);panel.add(Ui.space(12));
        JLabel error=new JLabel("Da 2 a 10 risposte. Ogni membro può votare una volta.");
        panel.add(error);panel.add(Ui.space(12));
        panel.add(Ui.row(8,Ui.button("Annulla",dialog::dispose),Ui.primary("Pubblica sondaggio",()->{
            String title=question.getText().strip();var options=new LinkedHashSet<String>();
            for(var field:fields){String value=field.getText().strip();if(!value.isEmpty()&&!options.add(value)){error.setText("Due opzioni hanno lo stesso testo.");return;}}
            if(title.isEmpty()||options.size()<2){error.setText("Inserisci una domanda e almeno due risposte.");return;}
            submit.accept(title,java.util.List.copyOf(options));dialog.dispose();
        })));
        dialog.setContentPane(panel);append.run();append.run();dialog.pack();dialog.setLocationRelativeTo(parent);
        SwingUtilities.invokeLater(question::requestFocusInWindow);dialog.setVisible(true);
    }
}
