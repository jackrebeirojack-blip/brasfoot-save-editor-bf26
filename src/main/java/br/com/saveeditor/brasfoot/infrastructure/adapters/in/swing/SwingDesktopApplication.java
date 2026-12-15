package br.com.saveeditor.brasfoot.infrastructure.adapters.in.swing;

import br.com.saveeditor.brasfoot.application.ports.out.LiveGamePort;
import br.com.saveeditor.brasfoot.presentation.presenter.BrasfootPresenter;
import com.formdev.flatlaf.FlatLightLaf;
import org.springframework.context.ConfigurableApplicationContext;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

public final class SwingDesktopApplication {
    private SwingDesktopApplication() { }

    public static void launch(ConfigurableApplicationContext context) {
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(new FlatLightLaf());
            } catch (Exception e) {
                System.err.println("Nao foi possivel iniciar o FlatLaf; usando o tema Swing padrao: " + e.getMessage());
            }
            Object[] options = {"Normal", "Live Editor"};
            String description = """
                    Normal — Abre save .s22 do Brasfoot antigo ou save .sav do BF26.
                    No BF26, selecione o brasfoot26.exe, a pasta ou o zip e depois abra o .sav.

                    Live Editor — Só para o Brasfoot antigo (.s22): conecta ao jogo aberto
                    e traz a carreira para as mesmas abas. Não funciona no BF26.
                    """;
            int choice = JOptionPane.showOptionDialog(null, description, "Modo do Brasfoot Save Editor",
                    JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null, options, options[0]);
            if (choice == JOptionPane.CLOSED_OPTION) {
                context.close();
                return;
            }
            SwingMainWindow window = new SwingMainWindow(context.getBean(BrasfootPresenter.class),
                    context.getBean(LiveGamePort.class), choice == 1);
            window.setVisible(true);
            if (choice == 1) window.connectLive();
        });
    }
}
