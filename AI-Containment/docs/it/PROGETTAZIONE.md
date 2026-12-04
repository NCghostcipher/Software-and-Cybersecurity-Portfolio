# AI-Containment — Progettazione

[Indice](../../README.md) | [English](../en/DESIGN.md)

**Riservato all’organizzatore: contiene dettagli della soluzione.**

## Progettazione ricostruita
La narrativa di contenimento scandisce tre moduli: coolant, relay, core. Difficoltà proposta: introduttiva a HTTP/API. Il sistema di suggerimenti accompagna chi non conosce ancora query string e header. Ogni modulo introduce una fonte diversa di dati controllati dal client. Il primo e l'ultimo usano parametri GET, il secondo un header. La sequenza impone di leggere gli indizi e applicarli nell'ordine; il reset permette di ripetere l'esercizio. La chat non pretende di essere un LLM e non necessita di chiavi API.
