export interface Invoice {
  id: string;
  invoiceNumber: string;
  status: string;
  issueDate: string;
  dueDate: string;
  totalHt: number;
  totalTva: number;
  totalTtc: number;
  notes: string;
  clientFullName: string;
  createdAt: string;
}
