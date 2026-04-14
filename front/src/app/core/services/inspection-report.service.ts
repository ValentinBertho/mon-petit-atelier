import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { InspectionReport, InspectionReportRequest } from '../models/inspection-report.model';
import { environment } from '../../../environments/environment';
import { DomSanitizer, SafeResourceUrl } from '@angular/platform-browser';

@Injectable({ providedIn: 'root' })
export class InspectionReportService {
  private readonly apiUrl = environment.apiUrl;

  constructor(private http: HttpClient) {}

  getReport(garageId: string, repairOrderId: string): Observable<InspectionReport> {
    return this.http.get<InspectionReport>(
      `${this.apiUrl}/garages/${garageId}/repair-orders/${repairOrderId}/inspection`
    );
  }

  saveReport(garageId: string, repairOrderId: string, request: InspectionReportRequest): Observable<InspectionReport> {
    return this.http.put<InspectionReport>(
      `${this.apiUrl}/garages/${garageId}/repair-orders/${repairOrderId}/inspection`,
      request
    );
  }

  sendToClient(garageId: string, repairOrderId: string, reportId: string): Observable<InspectionReport> {
    return this.http.post<InspectionReport>(
      `${this.apiUrl}/garages/${garageId}/repair-orders/${repairOrderId}/inspection/${reportId}/send`,
      null
    );
  }

  generateQuote(garageId: string, repairOrderId: string, reportId: string): Observable<InspectionReport> {
    return this.http.post<InspectionReport>(
      `${this.apiUrl}/garages/${garageId}/repair-orders/${repairOrderId}/inspection/${reportId}/generate-quote`,
      null
    );
  }

  downloadPdf(garageId: string, repairOrderId: string, reportId: string): Observable<Blob> {
    return this.http.get(
      `${this.apiUrl}/garages/${garageId}/repair-orders/${repairOrderId}/inspection/${reportId}/pdf`,
      { responseType: 'blob' }
    );
  }
}
