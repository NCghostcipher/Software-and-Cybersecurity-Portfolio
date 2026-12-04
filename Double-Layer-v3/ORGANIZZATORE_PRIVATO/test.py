"""Test di andata/ritorno e integrita del pacchetto."""
from pathlib import Path
from algoritmi import vigenere,column_encrypt,column_decrypt
root=Path(__file__).resolve().parent.parent
p=Path(__file__).resolve().parent
plain=(p/'plaintext_originale.txt').read_text(encoding='utf-8').rstrip('\r\n')
ct=(root/'PARTECIPANTI'/'ciphertext.txt').read_text(encoding='utf-8').rstrip('\r\n')
key='LUNA';order=(3,1,4,2)
assert column_encrypt(vigenere(plain,key),order)==ct
assert vigenere(column_decrypt(ct,order),key,True)==plain
assert 'FLAG{LUNA_COLONNE_FACILE}' in plain
assert 'FLAG{LUNA_COLONNE_FACILE}' not in ct
assert len(ct)%4==0
print('OK - ciphertext identico al generatore')
print('OK - trasposizione inversa e Vigenere inverse')
print('OK - flag recuperata ma non visibile nel ciphertext')
print('OK - lunghezza ciphertext:',len(ct))
