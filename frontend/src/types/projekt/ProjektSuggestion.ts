export interface ProjektSuggestion {
  id: string;
  projektnummer: string;
  title: string;
  zeitraum?: string;
  gemeinsameAdressen?: string[];
  vorgaengerProjektnummern?: string[];
}
