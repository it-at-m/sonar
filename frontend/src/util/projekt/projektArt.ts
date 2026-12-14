import { ProjektResponseDTOProjektArtEnum } from "@/api/generated/sonar-backend";

export function projektArtLabel(
  projektArt: ProjektResponseDTOProjektArtEnum | undefined
): string {
  if (projektArt === ProjektResponseDTOProjektArtEnum.FLAECHE) {
    return "Fläche";
  }
  if (projektArt === ProjektResponseDTOProjektArtEnum.UEBERSPANNUNG) {
    return "Überspannung";
  }
  return "";
}
