import type { LinkedProjektEintrag } from "@/types/projekt/LinkedProjektEintrag";
import type { Verknuepfungsstatus } from "@/types/projekt/Verknuepfungsstatus";

export interface ProjektTableRow {
  id?: string;
  projektnummer?: string;
  projektArt: string;
  stadtbezirk: string;
  abrechnungBeginn: string;
  abrechnungEnde: string;
  anzahlAdressen: number;
  linkedProjekte: LinkedProjektEintrag[];
  verknuepfungsstatus: Verknuepfungsstatus;
}
