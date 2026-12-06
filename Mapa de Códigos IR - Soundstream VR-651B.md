# Mapa de Códigos IR — Soundstream VR-651B

* **Protocolo:** NEC (32 bits)
* **Frecuencia portadora:** $38\text{ kHz}$
* **Dirección / Cabecera:** `0x807F`

---

## 1. Controles Principales y Audio

| Función | Byte Comando | Hexadecimal NEC | Código Decimal | Notas / Estado |
| :--- | :---: | :---: | :---: | :--- |
| **Encendido / Apagado (Power)** | `80` | `807F807F` | `2155817175` | Confirmado (Icono Power) |
| **Mute (Silencio)** | `D0` | `807FD02F` | `2155870215` | Confirmado |
| **Volumen +** | `12` | `807F12ED` | `2155815645` | Confirmado |
| **Volumen -** | — | *Trama Raw* | — | Confirmado (Raw 38kHz) |
| **Fuente / Mode (USB/BT/Radio)** | `10` | `807F10EF` | `2155811055` | Alterna entre entradas |
| **Bajo / Brillo (SEL)** | `0A` | `807F0AF5` | `2155808505` | Ajuste de ecualización / pantalla |
| **Loudness (Loud ON/OFF)** | `7A` | `807F7A85` | `2155837065` | Realce de graves y agudos |
| **Scan / AMS** | `E8` | `807FE817` | `2155865115` | Búsqueda automática de emisoras |

---

## 2. Controles de Reproducción y Navegación

| Función | Byte Comando | Hexadecimal NEC | Código Decimal | Notas / Estado |
| :--- | :---: | :---: | :---: | :--- |
| **Play / Pause** | `52` | `807F52AD` | `2155826865` | Confirmado |
| **Stop (Detener)** | — | *Trama Raw* | — | Confirmado (Raw 38kHz) |
| **Siguiente Pista / Sintonía +** | — | *Trama Raw* | — | Confirmado (Raw 38kHz) |
| **Pista Anterior / Sintonía -** | — | *Trama Raw* | — | Confirmado (Raw 38kHz) |
| **Avance Rápido (FF)** | — | `807FC837` | `2155853895` | Confirmado |
| **Retroceso Rápido (REW)** | — | `807FA857` | `2155845735` | Confirmado |
| **Carpeta / Navegación +** | — | `807FB847` | `2155841655` | Confirmado |
| **Carpeta / Navegación -** | — | `807F9867` | `2155825335` | Confirmado |
| **Repetir A-B (REP A-B)** | `C0` | `807FC03F` | `2155855935` | Repetición de segmento |
| **Aleatorio (Random / Shuffle)** | `E2` | `807FE21D` | `2155863585` | Reproducción aleatoria |
| **Menú / OSD / Setup** | `02` | `807F02FD` | `2155807485` | Confirmado |

---

## 3. Teclado Numérico (0 – 9)

| Botón | Byte Comando | Hexadecimal NEC | Código Decimal |
| :---: | :---: | :---: | :---: |
| **0** | `A2` | `807FA25D` | `2155847265` |
| **1** | `18` | `807F18E7` | `2155814115` |
| **2** | `22` | `807F22DD` | `2155816665` |
| **3** | `F0` | `807FF00F` | `2155868175` |
| **4** | `8A` | `807F8A75` | `2155841145` |
| **5** | `50` | `807F50AF` | `2155827375` |
| **6** | `78` | `807F7887` | `2155836555` |
| **7** | `70` | `807F708F` | `2155835535` |
| **8** | `CA` | `807FCA35` | `2155857475` |
| **9** | `58` | `807F58A7` | `2155829415` |

---

## 4. Botones Adicionales del Perfil Base (Pendientes de Etiquetar)

Estos botones ya formaban parte de tu captura original y funcionan en el radio:

* **Botón ID `a90c3045`:** Decimal `2155846245` (Icono Stop/Cuadro)
* **Botón ID `485b38ad`:** Decimal `2155806975` (Icono Play/Flecha)
* **Botón ID `18bde737`:** Decimal `2155860015` (Icono extra naranja)
* **Botón ID `b314187e`:** Decimal `2155850325` (Icono extra rojo)
* **Tramas Raw (38 kHz):**
  * **Raw 1 (`8e3da57f`):** `8892 4446 572 1638 572 546 572 546 546 546 572 546 572 546 546 546 572 546 572 546 572 1638 572 1638 572 1638 546 1664 546 1664 546 1664 546 1664 546 1664 546 1664 546 1664 546 546 572 1638 572 546 572 546 572 546 546 546 572 546 572 546 546 1664 546 546 572 1638 572 1638 572 1638 572 39728 8918 2210 546 39728`
  * **Raw 2 (`1c3bfa4c`):** `8892 4446 546 1664 546 546 572 546 572 546 546 546 572 546 572 546 546 572 546 546 572 1638 572 1638 572 1638 572 1638 572 1638 572 1638 572 1638 572 1638 572 1638 572 546 572 1638 572 1638 546 572 546 546 572 546 572 546 546 546 572 1638 572 546 572 546 546 1664 546 1664 546 1664 546 39676 8866 2210 572 39676`
  * **Raw 3 (`72eaf65f`):** `8892 4446 572 1638 572 546 546 546 572 546 572 546 546 572 546 546 572 546 572 546 546 1664 546 1664 546 1664 546 1664 546 1664 546 1664 546 1664 546 1664 546 1664 546 1664 546 546 572 546 572 546 546 1664 546 546 572 546 572 546 546 546 572 1638 572 1638 572 1638 572 546 572 1638 572 39676 8892 2210 546 39676`