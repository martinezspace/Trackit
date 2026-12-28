-- Statement files from three more banks
alter table import_batches drop constraint import_batches_format_check;
alter table import_batches add constraint import_batches_format_check
    check (format in ('ERSTE_CSV', 'MBANK_CSV', 'PKO_CSV', 'ING_CSV', 'REVOLUT_CSV', 'MILLENNIUM_CSV', 'PEKAO_CSV', 'ALIOR_CSV'));
