package afet112.model;

import java.time.LocalDateTime;

/** MySQL trigger'i tarafindan otomatik olusturulan olay durum degisiklik kaydi. */
public record OlayLog(int id, int olayId, String eskiDurum, String yeniDurum,
                      LocalDateTime degisimZamani, String notMetni) {
}
