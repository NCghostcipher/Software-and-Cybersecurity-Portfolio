"""Algoritmi classici per Double Layer V3 (solo organizzatore)."""

def vigenere(text, key, decrypt=False):
    """Sposta solo A-Z; non consuma la chiave su spazi, segni o cifre."""
    out=[]
    j=0
    for ch in text:
        if 'A' <= ch <= 'Z':
            shift=ord(key[j%len(key)]) - ord('A')
            if decrypt: shift=-shift
            out.append(chr((ord(ch)-ord('A')+shift)%26+ord('A')))
            j+=1
        else:
            out.append(ch)
    return ''.join(out)


def column_encrypt(text, order, pad='~'):
    """Scrivi per righe e leggi le colonne negli indici 1-based di order."""
    n=len(order)
    while len(text)%n: text += pad
    return ''.join(text[k-1::n] for k in order)


def column_decrypt(text, order, pad='~'):
    """Riempi ogni colonna nell'ordine noto e leggi la griglia per righe."""
    n=len(order)
    if len(text)%n:
        raise ValueError('La lunghezza non e divisibile per il numero di colonne')
    h=len(text)//n
    cols={}
    pos=0
    for k in order:
        cols[k]=text[pos:pos+h]
        pos+=h
    raw=''.join(cols[k][r] for r in range(h) for k in range(1,n+1))
    return raw.rstrip(pad)
