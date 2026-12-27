import type { ProjektVorlageResponseDTO } from "@/api/generated/sonar-backend";

import { ApiFactory } from "@/api/ApiFactory";
import {
  ResponseError,
  SpakooControllerApi,
} from "@/api/generated/sonar-backend";

export const SPAKOO_PROJEKTNUMMER_LENGTH = 14;

export interface ProjektVorlageLookupResult {
  data: ProjektVorlageResponseDTO | null;
  errorMessage: string;
}

export async function lookupProjektVorlage(
  projektnummer: string
): Promise<ProjektVorlageLookupResult> {
  if (projektnummer.length !== SPAKOO_PROJEKTNUMMER_LENGTH) {
    return {
      data: null,
      errorMessage: `Die SpaKoo-Projektnummer muss ${SPAKOO_PROJEKTNUMMER_LENGTH} Zeichen lang sein.`,
    };
  }
  try {
    const data =
      await ApiFactory.getInstance(SpakooControllerApi).getProjektVorlage(
        projektnummer
      );
    return { data, errorMessage: "" };
  } catch (error) {
    return { data: null, errorMessage: errorText(error) };
  }
}

function errorText(error: unknown): string {
  if (error instanceof ResponseError) {
    if (error.response.status === 404) {
      return "Zu dieser Projektnummer gibt es in SpaKoo kein Projekt.";
    }
    if (error.response.status === 403) {
      return "Sie sind für den Stadtbezirk dieses Projekts nicht zuständig.";
    }
  }
  return "Die Projektdaten aus SpaKoo konnten nicht abgerufen werden.";
}
