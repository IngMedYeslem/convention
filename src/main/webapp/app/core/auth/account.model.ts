export class Account {
  constructor(
    public activated: boolean,
    public authorities: string[],
    public firstName: string | null,
    public langKey: string,
    public lastName: string | null,
    public login: string,
    public imageUrl: string | null,
    public uniteOrgId: number | null = null,
    public uniteOrgNom: string | null = null,
    public niveauHierarchique: 'SERVICE' | 'DEPARTEMENT' | 'DIRECTION' | null = null,
    public doitChangerMotDePasse = false,
  ) {}
}
