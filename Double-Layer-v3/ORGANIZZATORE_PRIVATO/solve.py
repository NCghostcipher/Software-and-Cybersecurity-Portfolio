"""Soluzione di riferimento per organizzatore. Non distribuire."""
from pathlib import Path
from algoritmi import vigenere, column_decrypt
import sys

root=Path(__file__).resolve().parent.parent
path=Path(sys.argv[1]) if len(sys.argv)>1 else root/'PARTECIPANTI'/'ciphertext.txt'
cipher=path.read_text(encoding='utf-8').rstrip('\r\n')
order=(3,1,4,2)
key='LUNA'
phase1=column_decrypt(cipher,order)
plain=vigenere(phase1,key,decrypt=True)
print('=== DOPO IL RECUPERO DELLE COLONNE ===')
print(phase1)
print('\n=== DOPO LA DECIFRATURA VIGENERE ===')
print(plain)
