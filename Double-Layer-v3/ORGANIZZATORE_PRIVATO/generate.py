"""Rigenera il testo cifrato dal messaggio originale, usando due chiavi."""
from pathlib import Path
from algoritmi import vigenere, column_encrypt

ROOT=Path(__file__).resolve().parent.parent
KEY_VIG='LUNA'
ORDER=(3,1,4,2)
source=(Path(__file__).resolve().parent/'plaintext_originale.txt').read_text(encoding='utf-8').rstrip('\r\n')
first=vigenere(source,KEY_VIG)
second=column_encrypt(first,ORDER)
out=ROOT/'PARTECIPANTI'/'ciphertext.txt'
out.write_text(second+'\n',encoding='utf-8')
print('File generato:',out)
print('Lunghezza:',len(second),'caratteri')
