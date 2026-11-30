import type { ProjektAdresseResponseDTO } from "@/api/generated/sonar-backend";
import type { LinkedProjektEintrag } from "@/types/projekt/LinkedProjektEintrag";
import type { Verknuepfungsstatus } from "@/types/projekt/Verknuepfungsstatus";

export interface ProjektTableRow {
  id?: string;
  projektnummer?: string;
  stadtbezirk: string;
  abrechnungBeginn: string;
  abrechnungEnde: string;
  anzahlAdressen: number;
  adressen?: ProjektAdresseResponseDTO[];
  linkedProjekte: LinkedProjektEintrag[];
  verknuepfungsstatus: Verknuepfungsstatus;
}
