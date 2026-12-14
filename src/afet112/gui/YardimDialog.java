package afet112.gui;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JEditorPane;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Frame;

/** Uygulamayi ilk kez goren herkesin 30 saniyede anlamasi icin sade kullanim rehberi. */
public class YardimDialog extends JDialog {

    public YardimDialog(Frame sahip) {
        super(sahip, "112 Kriz Merkezi — Hızlı Kullanım Rehberi", true);

        setLayout(new BorderLayout());
        getContentPane().setBackground(Tema.ARKA_PLAN);

        JPanel ust = new JPanel(new BorderLayout());
        ust.setBackground(Tema.LACIVERT_KOYU);
        ust.setBorder(BorderFactory.createEmptyBorder(14, 18, 14, 18));
        JLabel baslik = new JLabel("112 AFET KRİZ MERKEZİ — 30 SANİYEDE KULLANIM REHBERİ");
        baslik.setFont(Tema.ALT_BASLIK);
        baslik.setForeground(Color.WHITE);
        ust.add(baslik, BorderLayout.WEST);
        add(ust, BorderLayout.NORTH);

        JEditorPane icerik = new JEditorPane("text/html", """
                <html><body style='font-family:Segoe UI,Arial;font-size:12px;color:#e2e8f0;padding:14px;background:#0d121c'>
                <h3 style='color:#fb7185;margin-top:0'>1. Hızlı Başlangıç & 5 Dakikalık Sunum Modu</h3>
                <ul>
                  <li><b>5 Dk Sunum Sihirbazı:</b> Sağ üstteki mor <b>5 Dk Sunum</b> butonuna basın; geri sayım kronometresi ve
                      4 hazır sahneyle tüm özellikleri tek tıkla sırayla oynatabilirsiniz.</li>
                  <li><b>Yeni İhbar & Tatbikatlar:</b> Sol komuta menüsünden <b>+ Yeni İhbar (Ctrl+N)</b>,
                      <b>Deprem Tatbikatı</b>, <b>Tsunami Tatbikatı</b>, <b>Orman Yangını</b> veya <b>Boğaz / KBRN</b> başlatabilirsiniz.</li>
                  <li><b>Vatandaş 112 Web & Telefon Simülatörü:</b> Üst çubuktaki <b>Vatandaş 112</b> ile gömülü HTTP sunucusunu
                      (<code>http://localhost:8112</code>) kullanın; mobilden veya masaüstü telefon simülatöründen canlı ihbar gönderin.</li>
                  <li><b>Kriz Karar Kartları & Operasyon Karnesi:</b> Tatbikat sırasında A/B karar kartları çıkar;
                      tatbikat sonunda puanlı <b>Operasyon Karnesi</b> ve olaylarda <b>MySQL Trigger Zaman Çizelgesi</b> izlenebilir.</li>
                </ul>

                <h3 style='color:#38bdf8'>2. Harita, Altyapı SCADA, İHA & Radar</h3>
                <ul>
                  <li><b>Canlı Ortam & Altyapı SCADA:</b> Büyük depremlerde enerji/GSM kesilir, doğalgaz kaçağı oluşur;
                      ilçeye tıklayıp <b>İGDAŞ Vanasını Uzaktan Kapat</b>, <b>Altyapı Ekibi Sevk Et</b> veya <b>İHA Termal Tara</b> deyin.</li>
                  <li><b>Boğaz Gemileri, Çakar & Radar Süpürme:</b> Boğaz KBRN kazasında trafik durur ve deniz bariyeri serilir;
                      <i>Radar</i> modunda 360° yeşil radar taraması, kara araçlarında ise kırmızı/mavi çakarlar ve Türkçe sesli telsiz anonsu çalışır.</li>
                  <li><b>Yangın Uçakları & Toplanma Alanları:</b> Uçaklar Karadeniz/Marmara'dan su ikmali yapar; ağır görevler
                      <code>BAKIMDA</code> döngüsüne girer; tahliye edilenler yeşil çadır toplanma alanlarına yerleştirilir.</li>
                </ul>

                <h3 style='color:#34d399'>3. Sol Komuta Menüsündeki Ekranlar</h3>
                <ul>
                  <li><b>Canlı Operasyon:</b> 5 canlı KPI kartı, ortam/altyapı şeritli harita, Aktif Olaylar / Binalar, Sahadaki Ekipler ve Telsiz Akışı.</li>
                  <li><b>Hasarlı Binalar & Toplanma Alanları:</b> Yıkık bina tahliyesi, toplanma alanı doluluk barları ve AFAD çadır kurulumu.</li>
                  <li><b>Tüm Olaylar / Ekipler / Hastaneler:</b> 15 uzman ekip türü (İHA, KBRN, Enerji & Altyapı dahil), 67 saha birimi ve Dijkstra hastane nakli.</li>
                  <li><b>İstatistik & Rapor:</b> SQL grafikleri, ilçe analizi ve yazdırılabilir <b>HTML/PDF Rapor & Karne</b>.</li>
                </ul>
                </body></html>
                """);
        icerik.setEditable(false);
        icerik.setBackground(Tema.KART_YUZEY);
        icerik.setCaretPosition(0);
        add(Tema.kaydirma(icerik), BorderLayout.CENTER);

        JPanel alt = new JPanel(new FlowLayout(FlowLayout.RIGHT, 12, 10));
        alt.setBackground(Tema.KART);
        alt.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, Tema.KENARLIK));
        JButton btnKapat = Tema.birincilButon("Anladım, Kapat");
        btnKapat.addActionListener(e -> dispose());
        alt.add(btnKapat);
        add(alt, BorderLayout.SOUTH);

        setSize(660, 540);
        setLocationRelativeTo(sahip);
    }
}
